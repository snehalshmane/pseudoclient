package com.pseudoclient.onboarding.domain;

import java.time.LocalDate;

public class SeniorManagingOfficial {
    private String fullLegalName;
    private LocalDate dateOfBirth;
    private String nationality;
    private String countryOfResidence;
    private String roleOrPosition;
    private String pepDeclaration;

    public String getFullLegalName() { return fullLegalName; }
    public void setFullLegalName(String fullLegalName) { this.fullLegalName = fullLegalName; }
    public LocalDate getDateOfBirth() { return dateOfBirth; }
    public void setDateOfBirth(LocalDate dateOfBirth) { this.dateOfBirth = dateOfBirth; }
    public String getNationality() { return nationality; }
    public void setNationality(String nationality) { this.nationality = nationality; }
    public String getCountryOfResidence() { return countryOfResidence; }
    public void setCountryOfResidence(String countryOfResidence) { this.countryOfResidence = countryOfResidence; }
    public String getRoleOrPosition() { return roleOrPosition; }
    public void setRoleOrPosition(String roleOrPosition) { this.roleOrPosition = roleOrPosition; }
    public String getPepDeclaration() { return pepDeclaration; }
    public void setPepDeclaration(String pepDeclaration) { this.pepDeclaration = pepDeclaration; }
}
