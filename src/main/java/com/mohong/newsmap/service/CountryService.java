package com.mohong.newsmap.service;

import com.mohong.newsmap.dto.CountryDTO;
import com.mohong.newsmap.dto.CountryLayerDTO;
import com.mohong.newsmap.dto.CountryRiskDTO;
import com.mohong.newsmap.entity.Country;
import com.mohong.newsmap.entity.NewsItem;
import com.mohong.newsmap.repository.CountryRepository;
import com.mohong.newsmap.repository.NewsItemRepository;
import com.mohong.newsmap.util.ContinentInference;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
public class CountryService {

    private final CountryRepository countryRepository;
    private final NewsItemRepository newsItemRepository;

    public CountryService(CountryRepository countryRepository,
                          NewsItemRepository newsItemRepository) {
        this.countryRepository = countryRepository;
        this.newsItemRepository = newsItemRepository;
    }

    public List<CountryDTO> getAllCountries() {
        return countryRepository.findByCodeNotOrderBySortOrderAscIdAsc(Country.GLOBAL).stream()
                .map(this::toDTO)
                .collect(Collectors.toList());
    }

    public CountryDTO getCountryByCode(String code) {
        return countryRepository.findByCode(code.toUpperCase())
                .map(this::toDTO)
                .orElse(null);
    }

    /**
     * 获取所有国家的风险地图数据（含新闻计数）。
     */
    public List<CountryRiskDTO> getAllCountriesWithRisk() {
        // 预计算各国新闻统计
        List<NewsItem> allActive = newsItemRepository.findAllActive();
        Map<String, List<NewsItem>> byCountry = allActive.stream()
                .collect(Collectors.groupingBy(n -> n.getCountry().getCode()));

        return countryRepository.findByCodeNotOrderBySortOrderAscIdAsc(Country.GLOBAL).stream().map(country -> {
            CountryRiskDTO dto = new CountryRiskDTO();
            dto.setCode(country.getCode());
            dto.setNameCn(country.getNameCn());
            dto.setNameEn(country.getNameEn());
            dto.setRiskScore(country.getRiskScore());
            dto.setContinentCode(ContinentInference.continentOf(country.getCode()));

            List<NewsItem> countryNews = byCountry.getOrDefault(country.getCode(), List.of());
            dto.setNewsCount(countryNews.size());
            dto.setCritCount((int) countryNews.stream().filter(n -> "CRIT".equals(n.getSeverity())).count());
            dto.setWarnCount((int) countryNews.stream().filter(n -> "WARN".equals(n.getSeverity())).count());

            return dto;
        }).collect(Collectors.toList());
    }

    private CountryDTO toDTO(Country country) {
        CountryDTO dto = new CountryDTO();
        dto.setCode(country.getCode());
        dto.setNameCn(country.getNameCn());
        dto.setNameEn(country.getNameEn());
        dto.setContinentCode(ContinentInference.continentOf(country.getCode()));
        dto.setCapitalCity(country.getCapitalCity());
        dto.setPopulation(country.getPopulation());
        dto.setGdpBillions(country.getGdpBillions());
        dto.setFlagEmoji(country.getFlagEmoji());
        dto.setRiskScore(country.getRiskScore());
        dto.setGlobal(Country.GLOBAL.equals(country.getCode()));
        return dto;
    }

    /**
     * 获取所有国家的图层叠加数据（人口、GDP、风险评分）。
     */
    public List<CountryLayerDTO> getAllCountriesWithLayers() {
        return countryRepository.findByCodeNotOrderBySortOrderAscIdAsc(Country.GLOBAL).stream()
                .map(this::toLayerDTO)
                .collect(Collectors.toList());
    }

    private CountryLayerDTO toLayerDTO(Country country) {
        CountryLayerDTO dto = new CountryLayerDTO();
        dto.setCode(country.getCode());
        dto.setNameCn(country.getNameCn());
        dto.setPopulation(country.getPopulation());
        dto.setGdpBillions(country.getGdpBillions());
        dto.setRiskScore(country.getRiskScore());
        return dto;
    }
}