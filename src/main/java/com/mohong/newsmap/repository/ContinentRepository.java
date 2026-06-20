package com.mohong.newsmap.repository;

import com.mohong.newsmap.entity.Continent;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ContinentRepository extends JpaRepository<Continent, Long> {

    List<Continent> findAllByOrderBySortOrderAsc();
}