package com.mohong.newsmap.dto;

public class CountryCorrelationDTO {

    private String sourceCode;
    private String sourceNameCn;
    private String targetCode;
    private String targetNameCn;
    private Integer count;

    public CountryCorrelationDTO() {
    }

    public CountryCorrelationDTO(String sourceCode, String sourceNameCn,
                                  String targetCode, String targetNameCn,
                                  Integer count) {
        this.sourceCode = sourceCode;
        this.sourceNameCn = sourceNameCn;
        this.targetCode = targetCode;
        this.targetNameCn = targetNameCn;
        this.count = count;
    }

    public String getSourceCode() {
        return sourceCode;
    }

    public void setSourceCode(String sourceCode) {
        this.sourceCode = sourceCode;
    }

    public String getSourceNameCn() {
        return sourceNameCn;
    }

    public void setSourceNameCn(String sourceNameCn) {
        this.sourceNameCn = sourceNameCn;
    }

    public String getTargetCode() {
        return targetCode;
    }

    public void setTargetCode(String targetCode) {
        this.targetCode = targetCode;
    }

    public String getTargetNameCn() {
        return targetNameCn;
    }

    public void setTargetNameCn(String targetNameCn) {
        this.targetNameCn = targetNameCn;
    }

    public Integer getCount() {
        return count;
    }

    public void setCount(Integer count) {
        this.count = count;
    }
}
