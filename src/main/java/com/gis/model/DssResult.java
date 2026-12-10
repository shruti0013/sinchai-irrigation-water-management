package com.gis.model;

public class DssResult {

    private String wuaCode;
    private String wuaName;
    private String season;

    private double entitlementMcm;
    private double demandMcm;
    private double previousReleaseMcm;
    private double remainingRequirementMcm;
    private double eligibleRequirementMcm;
    private double scenarioAllocationMcm;
    private double availableWaterMcm;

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

    public double getEntitlementMcm() {
        return entitlementMcm;
    }

    public void setEntitlementMcm(double entitlementMcm) {
        this.entitlementMcm = entitlementMcm;
    }

    public double getDemandMcm() {
        return demandMcm;
    }

    public void setDemandMcm(double demandMcm) {
        this.demandMcm = demandMcm;
    }

    public double getPreviousReleaseMcm() {
        return previousReleaseMcm;
    }

    public void setPreviousReleaseMcm(double previousReleaseMcm) {
        this.previousReleaseMcm = previousReleaseMcm;
    }

    public double getRemainingRequirementMcm() {
        return remainingRequirementMcm;
    }

    public void setRemainingRequirementMcm(double remainingRequirementMcm) {
        this.remainingRequirementMcm = remainingRequirementMcm;
    }

    public double getEligibleRequirementMcm() {
        return eligibleRequirementMcm;
    }

    public void setEligibleRequirementMcm(double eligibleRequirementMcm) {
        this.eligibleRequirementMcm = eligibleRequirementMcm;
    }

    public double getScenarioAllocationMcm() {
        return scenarioAllocationMcm;
    }

    public void setScenarioAllocationMcm(double scenarioAllocationMcm) {
        this.scenarioAllocationMcm = scenarioAllocationMcm;
    }

    public double getAvailableWaterMcm() {
        return availableWaterMcm;
    }

    public void setAvailableWaterMcm(double availableWaterMcm) {
        this.availableWaterMcm = availableWaterMcm;
    }
}