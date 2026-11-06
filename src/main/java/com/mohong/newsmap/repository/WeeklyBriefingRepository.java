package com.mohong.newsmap.repository;

import com.mohong.newsmap.entity.WeeklyBriefing;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface WeeklyBriefingRepository extends JpaRepository<WeeklyBriefing, Long> {

    Optional<WeeklyBriefing> findByWeekStart(LocalDate weekStart);

    List<WeeklyBriefing> findTop20ByOrderByWeekStartDesc();
}
