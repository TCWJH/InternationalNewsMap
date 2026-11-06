package com.mohong.newsmap.repository;

import com.mohong.newsmap.entity.DailyBriefing;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.Optional;

public interface DailyBriefingRepository extends JpaRepository<DailyBriefing, Long> {

    Optional<DailyBriefing> findByBriefDate(LocalDate briefDate);
}
