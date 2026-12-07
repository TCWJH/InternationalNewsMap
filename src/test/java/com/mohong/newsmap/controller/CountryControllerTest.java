package com.mohong.newsmap.controller;

import com.mohong.newsmap.dto.CountryDTO;
import com.mohong.newsmap.dto.CountryLayerDTO;
import com.mohong.newsmap.dto.CountryRiskDTO;
import com.mohong.newsmap.service.CountryService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * CountryController 层测试（standalone MockMvc + Mockito）。
 */
@ExtendWith(MockitoExtension.class)
class CountryControllerTest {

    @Mock
    private CountryService countryService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new CountryController(countryService)).build();
    }

    @Test
    @DisplayName("GET /api/countries：返回国家列表")
    void listReturnsCountries() throws Exception {
        when(countryService.getAllCountries()).thenReturn(List.of(country("CN", "中国")));

        mockMvc.perform(get("/api/countries"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].code").value("CN"))
                .andExpect(jsonPath("$[0].nameCn").value("中国"));
    }

    @Test
    @DisplayName("GET /api/countries/{code}：存在时返回详情")
    void detailReturnsCountry() throws Exception {
        when(countryService.getCountryByCode("CN")).thenReturn(country("CN", "中国"));

        mockMvc.perform(get("/api/countries/CN"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("CN"));
    }

    @Test
    @DisplayName("GET /api/countries/{code}：不存在返回 404")
    void detailReturnsNotFound() throws Exception {
        when(countryService.getCountryByCode("XX")).thenReturn(null);

        mockMvc.perform(get("/api/countries/XX"))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("GET /api/countries/risk-map：返回风险数据")
    void riskMapReturnsRiskDtos() throws Exception {
        CountryRiskDTO risk = new CountryRiskDTO();
        risk.setCode("US");
        risk.setNameCn("美国");
        risk.setRiskScore(7.5f);
        risk.setNewsCount(12);
        when(countryService.getAllCountriesWithRisk()).thenReturn(List.of(risk));

        mockMvc.perform(get("/api/countries/risk-map"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].code").value("US"))
                .andExpect(jsonPath("$[0].newsCount").value(12));
    }

    @Test
    @DisplayName("GET /api/countries/layers：返回图层数据")
    void layersReturnLayerDtos() throws Exception {
        CountryLayerDTO layer = new CountryLayerDTO();
        layer.setCode("JP");
        layer.setNameCn("日本");
        layer.setPopulation(125000000L);
        when(countryService.getAllCountriesWithLayers()).thenReturn(List.of(layer));

        mockMvc.perform(get("/api/countries/layers"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].code").value("JP"))
                .andExpect(jsonPath("$[0].population").value(125000000));
    }

    private static CountryDTO country(String code, String nameCn) {
        CountryDTO dto = new CountryDTO();
        dto.setCode(code);
        dto.setNameCn(nameCn);
        return dto;
    }
}
