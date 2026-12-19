package com.truckingsystem.service;

import com.truckingsystem.common.EmailAlreadyRegisteredException;
import com.truckingsystem.common.EmailNotConfirmedException;
import com.truckingsystem.common.ExternalIdentityProviderException;
import com.truckingsystem.common.InvalidCredentialsException;
import com.truckingsystem.common.InvalidSignUpRequestException;
import com.truckingsystem.common.IdentityProviderConfigurationException;
import com.truckingsystem.pojo.SignInRequest;
import com.truckingsystem.pojo.SignUpRequest;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import java.util.Map;
import java.util.UUID;
import java.nio.charset.StandardCharsets;
import org.springframework.web.util.UriUtils;
import java.util.regex.Pattern;

@Component
public class SupabaseAuthClient {
    private static final JsonMapper JSON_MAPPER = JsonMapper.builder().build();
    private static final Pattern VALID_EMAIL =
            Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");

    private final RestClient restClient;
    private final String baseUrl;
    private final String apiKey;
    private final String serviceRoleKey;
    private final String inviteRedirectUrl;

    public SupabaseAuthClient(
            @Value("${supabase.url}") String baseUrl,
            @Value("${supabase.anon-key}") String apiKey,
            @Value("${supabase.service-role-key:}") String serviceRoleKey,
            @Value("${supabase.invite-redirect-url:}") String inviteRedirectUrl) {
        this.restClient = RestClient.builder().build();
        this.baseUrl = baseUrl.replaceAll("/+$", "");
        this.apiKey = apiKey;
        this.serviceRoleKey = serviceRoleKey;
        this.inviteRedirectUrl = inviteRedirectUrl;
    }

    public SupabaseUser inviteUserByEmail(
            String email, String firstName, String lastName, UUID companyId, String companyRole) {
        if (serviceRoleKey == null || serviceRoleKey.isBlank()) {
            throw new IdentityProviderConfigurationException(
                    "Company email invitations are not configured; set SUPABASE_SERVICE_ROLE_KEY");
        }
        JsonNode user;
        try {
            String inviteUri = baseUrl + "/auth/v1/invite";
            if (inviteRedirectUrl != null && !inviteRedirectUrl.isBlank()) {
                inviteUri += "?redirect_to="
                        + UriUtils.encodeQueryParam(inviteRedirectUrl, StandardCharsets.UTF_8);
            }
            var request = restClient.post()
                    .uri(inviteUri)
                    .contentType(MediaType.APPLICATION_JSON)
                    .header("apikey", serviceRoleKey)
                    .header("Authorization", "Bearer " + serviceRoleKey)
                    .body(Map.of(
                            "email", email,
                            "data", Map.of(
                                    "first_name", firstName,
                                    "last_name", lastName,
                                    "company_id", companyId.toString(),
                                    "company_role", companyRole)));
            user = request.retrieve().body(JsonNode.class);
        } catch (RestClientResponseException exception) {
            String providerMessage = extractProviderMessage(exception.getResponseBodyAsString());
            if (exception.getStatusCode().value() == 422
                    || providerMessage.toLowerCase().contains("already registered")) {
                throw new EmailAlreadyRegisteredException();
            }
            throw new ExternalIdentityProviderException(
                    "Supabase could not send the invitation (HTTP " + exception.getStatusCode().value()
                            + "): " + providerMessage,
                    exception);
        } catch (RuntimeException exception) {
            if (exception instanceof EmailAlreadyRegisteredException
                    || exception instanceof ExternalIdentityProviderException) {
                throw exception;
            }
            throw new ExternalIdentityProviderException("Could not reach Supabase Auth", exception);
        }
        if (user == null || !user.hasNonNull("id") || !user.hasNonNull("email")) {
            throw new ExternalIdentityProviderException("Supabase Auth returned an incomplete invitation response");
        }
        try {
            UUID.fromString(user.get("id").asText());
        } catch (IllegalArgumentException exception) {
            throw new ExternalIdentityProviderException("Supabase Auth returned an invalid user ID", exception);
        }
        return new SupabaseUser(user.get("id").asText(), user.get("email").asText(), null);
    }

    public SupabaseUser signUp(SignUpRequest request) {
        JsonNode response;
        String signupEmail = effectiveSignupEmail(request.email());
        try {
            response = restClient.post()
                    .uri(baseUrl + "/auth/v1/signup")
                    .contentType(MediaType.APPLICATION_JSON)
                    .header("apikey", apiKey)
                    .body(Map.of(
                            "email", signupEmail,
                            "password", request.password(),
                            "data", Map.of(
                                    "first_name", request.firstName().trim(),
                                    "last_name", request.lastName().trim())))
                    .retrieve()
                    .body(JsonNode.class);
        } catch (RestClientResponseException exception) {
            String providerMessage = extractProviderMessage(exception.getResponseBodyAsString());
            if (exception.getStatusCode().value() == 409
                    || providerMessage.toLowerCase().contains("already registered")) {
                throw new EmailAlreadyRegisteredException();
            }
            if (exception.getStatusCode().is4xxClientError()
                    && exception.getStatusCode().value() != 401
                    && exception.getStatusCode().value() != 403) {
                throw new InvalidSignUpRequestException(providerMessage);
            }
            throw new ExternalIdentityProviderException(
                    "Supabase Auth rejected signup (HTTP " + exception.getStatusCode().value()
                            + "): " + providerMessage,
                    exception);
        } catch (RuntimeException exception) {
            if (exception instanceof EmailAlreadyRegisteredException
                    || exception instanceof ExternalIdentityProviderException) {
                throw exception;
            }
            throw new ExternalIdentityProviderException("Could not reach Supabase Auth", exception);
        }

        JsonNode user = response == null ? null : response.hasNonNull("user") ? response.get("user") : response;
        if (user == null || !user.hasNonNull("id") || !user.hasNonNull("email")) {
            throw new ExternalIdentityProviderException("Supabase Auth returned an incomplete signup response");
        }
        JsonNode identities = user.get("identities");
        if (identities != null && identities.isArray() && identities.isEmpty()) {
            throw new EmailAlreadyRegisteredException();
        }

        UUID userId;
        try {
            userId = UUID.fromString(user.get("id").asText());
        } catch (IllegalArgumentException exception) {
            throw new ExternalIdentityProviderException("Supabase Auth returned an invalid user ID", exception);
        }

        String accessToken = response.hasNonNull("access_token")
                ? response.get("access_token").asText()
                : null;
        return new SupabaseUser(userId.toString(), user.get("email").asText(), accessToken);
    }

    public SupabaseUser getConfirmedUser(String accessToken) {
        JsonNode user;
        try {
            user = restClient.get()
                    .uri(baseUrl + "/auth/v1/user")
                    .header("apikey", apiKey)
                    .header("Authorization", "Bearer " + accessToken)
                    .retrieve()
                    .body(JsonNode.class);
        } catch (RestClientResponseException exception) {
            throw new ExternalIdentityProviderException(
                    "Supabase could not verify the authenticated user (HTTP "
                            + exception.getStatusCode().value() + ")",
                    exception);
        } catch (RuntimeException exception) {
            if (exception instanceof ExternalIdentityProviderException) {
                throw exception;
            }
            throw new ExternalIdentityProviderException("Could not reach Supabase Auth", exception);
        }

        if (user == null || !user.hasNonNull("id") || !user.hasNonNull("email")) {
            throw new ExternalIdentityProviderException("Supabase Auth returned an incomplete user profile");
        }
        UUID userId;
        try {
            userId = UUID.fromString(user.get("id").asText());
        } catch (IllegalArgumentException exception) {
            throw new ExternalIdentityProviderException("Supabase Auth returned an invalid user ID", exception);
        }

        return new SupabaseUser(userId.toString(), user.get("email").asText(), null);
    }

    public SupabaseUser signIn(SignInRequest request) {
        JsonNode response;
        try {
            response = restClient.post()
                    .uri(baseUrl + "/auth/v1/token?grant_type=password")
                    .contentType(MediaType.APPLICATION_JSON)
                    .header("apikey", apiKey)
                    .body(Map.of(
                            "email", request.email().trim(),
                            "password", request.password()))
                    .retrieve()
                    .body(JsonNode.class);
        } catch (RestClientResponseException exception) {
            String providerMessage = extractProviderMessage(exception.getResponseBodyAsString());
            if (providerMessage.toLowerCase().contains("email not confirmed")) {
                throw new EmailNotConfirmedException();
            }
            if (exception.getStatusCode().value() == 400
                    || exception.getStatusCode().value() == 401) {
                throw new InvalidCredentialsException();
            }
            throw new ExternalIdentityProviderException(
                    "Supabase Auth rejected sign-in (HTTP " + exception.getStatusCode().value()
                            + "): " + providerMessage,
                    exception);
        } catch (RuntimeException exception) {
            if (exception instanceof EmailNotConfirmedException
                    || exception instanceof InvalidCredentialsException
                    || exception instanceof ExternalIdentityProviderException) {
                throw exception;
            }
            throw new ExternalIdentityProviderException("Could not reach Supabase Auth", exception);
        }

        JsonNode user = response == null ? null : response.get("user");
        if (user == null || !user.hasNonNull("id") || !user.hasNonNull("email")) {
            throw new ExternalIdentityProviderException("Supabase Auth returned an incomplete sign-in response");
        }
        UUID userId;
        try {
            userId = UUID.fromString(user.get("id").asText());
        } catch (IllegalArgumentException exception) {
            throw new ExternalIdentityProviderException("Supabase Auth returned an invalid user ID", exception);
        }
        if (!user.hasNonNull("email_confirmed_at") && !user.hasNonNull("confirmed_at")) {
            throw new EmailNotConfirmedException();
        }
        if (!response.hasNonNull("access_token") || !response.hasNonNull("refresh_token")) {
            throw new ExternalIdentityProviderException("Supabase Auth returned incomplete session tokens");
        }

        return new SupabaseUser(
                userId.toString(),
                user.get("email").asText(),
                response.get("access_token").asText(),
                response.get("refresh_token").asText(),
                response.hasNonNull("expires_in") ? response.get("expires_in").asLong() : null,
                response.hasNonNull("token_type") ? response.get("token_type").asText() : "bearer",
                true);
    }

    private String effectiveSignupEmail(String requestedEmail) {
        if (requestedEmail != null) {
            String trimmed = requestedEmail.trim();
            if (VALID_EMAIL.matcher(trimmed).matches()) {
                return trimmed;
            }
        }
        return "signup-" + UUID.randomUUID() + "@freightloom.invalid";
    }

    private String extractProviderMessage(String responseBody) {
        if (responseBody != null && !responseBody.isBlank()) {
            try {
                JsonNode body = JSON_MAPPER.readTree(responseBody);
                for (String field : new String[]{"msg", "message", "error_description", "error"}) {
                    JsonNode message = body.get(field);
                    if (message != null && message.isTextual() && !message.asText().isBlank()) {
                        return safeMessage(message.asText());
                    }
                }
            } catch (JacksonException ignored) {
                return safeMessage(responseBody);
            }
        }
        return "Supabase did not provide an error description";
    }

    private String safeMessage(String message) {
        String sanitized = message.replaceAll("[\\p{Cntrl}&&[^\\r\\n\\t]]", " ")
                .replaceAll("\\s+", " ")
                .trim();
        return sanitized.substring(0, Math.min(sanitized.length(), 300));
    }

    public record SupabaseUser(
            String subject,
            String email,
            String accessToken,
            String refreshToken,
            Long expiresIn,
            String tokenType,
            boolean emailConfirmed) {
        public SupabaseUser(String subject, String email, String accessToken) {
            this(subject, email, accessToken, null, null, null, true);
        }
    }
}
