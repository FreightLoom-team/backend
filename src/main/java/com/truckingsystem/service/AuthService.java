package com.truckingsystem.service;

import com.truckingsystem.common.EmailAlreadyRegisteredException;
import com.truckingsystem.common.InvalidCredentialsException;
import com.truckingsystem.common.InvalidSignUpRequestException;
import com.truckingsystem.entity.UserAccount;
import com.truckingsystem.entity.UserStatus;
import com.truckingsystem.pojo.SignInRequest;
import com.truckingsystem.pojo.SignInResponse;
import com.truckingsystem.pojo.SignUpRequest;
import com.truckingsystem.pojo.SignUpResponse;
import com.truckingsystem.repository.UserAccountRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

@Service
public class AuthService {
    private final UserAccountRepository userAccountRepository;
    private final SupabaseAuthClient supabaseAuthClient;

    public AuthService(
            UserAccountRepository userAccountRepository,
            SupabaseAuthClient supabaseAuthClient) {
        this.userAccountRepository = userAccountRepository;
        this.supabaseAuthClient = supabaseAuthClient;
    }

    @Transactional
    public SignUpResponse signUp(SignUpRequest request) {
        SupabaseAuthClient.SupabaseUser identity = supabaseAuthClient.signUp(request);
        String subject = identity.subject();
        String email = identity.email().trim().toLowerCase(Locale.ROOT);

        UserAccount user = userAccountRepository.findByExternalSubject(subject)
                .or(() -> userAccountRepository.findByEmailIgnoreCase(email))
                .orElseGet(UserAccount::new);
        if (user.getStatus() != null && user.getStatus() != UserStatus.ACTIVE) {
            throw new InvalidSignUpRequestException("User account is not active");
        }
        if (user.getId() == null
                && userAccountRepository.existsByEmailIgnoreCase(email)) {
            throw new EmailAlreadyRegisteredException();
        }

        user.setExternalSubject(subject);
        user.setEmail(email);
        user.setFirstName(request.firstName().trim());
        user.setLastName(request.lastName().trim());
        user.setDisplayName(user.getFirstName() + " " + user.getLastName());
        user.setStatus(UserStatus.INVITED);
        user = userAccountRepository.saveAndFlush(user);

        return new SignUpResponse(
                user.getId(), null, user.getFirstName(), user.getLastName(), user.getEmail(),
                null, null, identity.accessToken(), user.getStatus());
    }

    @Transactional
    public SignInResponse signIn(SignInRequest request) {
        SupabaseAuthClient.SupabaseUser identity = supabaseAuthClient.signIn(request);
        String email = identity.email().trim().toLowerCase(Locale.ROOT);
        UserAccount user = userAccountRepository.findByExternalSubject(identity.subject())
                .or(() -> userAccountRepository.findByEmailIgnoreCase(email))
                .orElseThrow(InvalidCredentialsException::new);

        if (!email.equalsIgnoreCase(user.getEmail())
                || (user.getExternalSubject() != null
                    && !user.getExternalSubject().equals(identity.subject()))) {
            throw new InvalidCredentialsException();
        }
        boolean shouldPersist = user.getExternalSubject() == null;
        if (shouldPersist) {
            user.setExternalSubject(identity.subject());
        }
        if (user.getStatus() == UserStatus.INVITED && identity.emailConfirmed()) {
            user.setStatus(UserStatus.ACTIVE);
            shouldPersist = true;
        } else if (user.getStatus() != UserStatus.ACTIVE) {
            throw new InvalidCredentialsException();
        }
        if (shouldPersist) {
            user = userAccountRepository.saveAndFlush(user);
        }

        return new SignInResponse(
                user.getId(),
                user.getFirstName(),
                user.getLastName(),
                user.getEmail(),
                user.getStatus(),
                identity.accessToken(),
                identity.refreshToken(),
                identity.expiresIn(),
                identity.tokenType());
    }
}
