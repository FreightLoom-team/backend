package com.truckingsystem.repository;

import com.truckingsystem.entity.Trailer;
import org.springframework.data.repository.Repository;

import java.util.List;
import java.util.UUID;

public interface TrailerRepository extends Repository<Trailer, UUID> {
    Trailer save(Trailer trailer);

    List<Trailer> findAllByCompanyIdOrderByTrailerNumber(UUID companyId);
}
