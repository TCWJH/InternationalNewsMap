package com.mohong.newsmap.repository;

import com.mohong.newsmap.entity.Country;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CountryRepository extends JpaRepository<Country, Long> {

    Optional<Country> findByCode(String code);

    /**
     * 真实国家（排除全球聚合流 {@link Country#GLOBAL}）。国家列表、风险地图、图层三类
     * 「按国家铺开」的接口都用它，否则「全球」会作为一个没有经纬度的伪国家混进地图与统计。
     */
    List<Country> findByCodeNotOrderBySortOrderAscIdAsc(String code);
}