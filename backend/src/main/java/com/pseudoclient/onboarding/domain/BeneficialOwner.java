package com.pseudoclient.onboarding.domain;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public class BeneficialOwner {
    private String id = UUID.randomUUID().toString();
    private String fullLegalName;
    private LocalDate dateOfBirth;
    private String nationality;
    private String countryOfResidence;
    private BigDecimal ownershipPercentage;
    private String pepDeclaration;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getFullLegalName() { return fullLegalName; }
    public void setFullLegalName(String fullLegalName) { this.fullLegalName = fullLegalName; }
    public LocalDate getDateOfBirth() { return dateOfBirth; }
    public void setDateOfBirth(LocalDate dateOfBirth) { this.dateOfBirth = dateOfBirth; }
    public String getNationality() { return nationality; }
    public void setNationality(String nationality) { this.nationality = nationality; }
    public String getCountryOfResidence() { return countryOfResidence; }
    public void setCountryOfResidence(String countryOfResidence) { this.countryOfResidence = countryOfResidence; }
    public BigDecimal getOwnershipPercentage() { return ownershipPercentage; }
    public void setOwnershipPercentage(BigDecimal ownershipPercentage) { this.ownershipPercentage = ownershipPercentage; }
    public String getPepDeclaration() { return pepDeclaration; }
    public void setPepDeclaration(String pepDeclaration) { this.pepDeclaration = pepDeclaration; }
}
