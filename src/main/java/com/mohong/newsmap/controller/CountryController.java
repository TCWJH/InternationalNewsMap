package com.mohong.newsmap.controller;

import com.mohong.newsmap.dto.ContinentDTO;
import com.mohong.newsmap.dto.CountryDTO;
import com.mohong.newsmap.dto.CountryLayerDTO;
import com.mohong.newsmap.dto.CountryRiskDTO;
import com.mohong.newsmap.service.CountryService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/countries")
public class CountryController {

    private final CountryService countryService;

    public CountryController(CountryService countryService) {
        this.countryService = countryService;
    }

    @GetMapping
    public ResponseEntity<List<CountryDTO>> getAllCountries() {
        return ResponseEntity.ok(countryService.getAllCountries());
    }

    @GetMapping("/{code}")
    public ResponseEntity<CountryDTO> getCountry(@PathVariable String code) {
        CountryDTO dto = countryService.getCountryByCode(code);
        if (dto != null) {
            return ResponseEntity.ok(dto);
        }
        return ResponseEntity.notFound().build();
    }

    @GetMapping("/continents")
    public ResponseEntity<List<ContinentDTO>> getAllContinents() {
        return ResponseEntity.ok(countryService.getAllContinents());
    }

    /**
     * GET /api/countries/resolve?name=United+States
     * 解析国家名或别名为标准 code。
     */
    @GetMapping("/resolve")
    public ResponseEntity<String> resolveCountryName(@RequestParam String name) {
        String code = countryService.resolveCountryCode(name);
        if (code != null) {
            return ResponseEntity.ok(code);
        }
        return ResponseEntity.notFound().build();
    }

    /**
     * GET /api/countries/risk-map
     * 获取所有国家的风险地图数据（含新闻计数）。
     */
    @GetMapping("/risk-map")
    public ResponseEntity<List<CountryRiskDTO>> getRiskMap() {
        return ResponseEntity.ok(countryService.getAllCountriesWithRisk());
    }

    /**
     * GET /api/countries/layers
     * 获取所有国家的图层叠加数据（人口、GDP、风险评分）。
     */
    @GetMapping("/layers")
    public ResponseEntity<List<CountryLayerDTO>> getCountryLayers() {
        return ResponseEntity.ok(countryService.getAllCountriesWithLayers());
    }
}