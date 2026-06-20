package com.mohong.newsmap.repository;

import com.mohong.newsmap.entity.CountryAlias;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface CountryAliasRepository extends JpaRepository<CountryAlias, Long> {

    Optional<CountryAlias> findByAliasName(String aliasName);
}