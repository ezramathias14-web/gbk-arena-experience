package com.gbkarena.repository;

import com.gbkarena.model.StadiumSection;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface StadiumSectionRepository extends JpaRepository<StadiumSection, Long> {
    List<StadiumSection> findAllByOrderBySortOrderAsc();
    Optional<StadiumSection> findByCodeIgnoreCase(String code);
}
