package com.gis.model;

public class WaterEntitlement {
    private java.math.BigDecimal approvedMcm = java.math.BigDecimal.ZERO;

    public java.math.BigDecimal getApprovedMcm() { return approvedMcm; }

    public void setApprovedMcm(java.math.BigDecimal approvedMcm) { this.approvedMcm = approvedMcm; }


    private int entitlementId;
    private String wuaCode;
    private String wuaName;
    private String season;
    private int seasonYear;
    private double entitlementMcm;
    private String unit;
    private String remarks;
    private boolean active;

    public int getEntitlementId() {
        return entitlementId;
    }

    public void setEntitlementId(int entitlementId) {
        this.entitlementId = entitlementId;
    }

    public String getWuaCode() {
        return wuaCode;
    }

    public void setWuaCode(String wuaCode) {
        this.wuaCode = wuaCode;
    }

    public String getWuaName() {
        return wuaName;
    }

    public void setWuaName(String wuaName) {
        this.wuaName = wuaName;
    }

    public String getSeason() {
        return season;
    }

    public void setSeason(String season) {
        this.season = season;
    }

    public int getSeasonYear() {
        return seasonYear;
    }

    public void setSeasonYear(int seasonYear) {
        this.seasonYear = seasonYear;
    }

    public double getEntitlementMcm() {
        return entitlementMcm;
    }

    public void setEntitlementMcm(double entitlementMcm) {
        this.entitlementMcm = entitlementMcm;
    }

    public String getUnit() {
        return unit;
    }

    public void setUnit(String unit) {
        this.unit = unit;
    }

    public String getRemarks() {
        return remarks;
    }

    public void setRemarks(String remarks) {
        this.remarks = remarks;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }
}