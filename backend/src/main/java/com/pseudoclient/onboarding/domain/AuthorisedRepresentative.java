package com.pseudoclient.onboarding.domain;

import java.time.LocalDate;

public class AuthorisedRepresentative {
    private String fullLegalName;
    private String roleOrTitle;
    private LocalDate dateOfBirth;
    private String nationality;
    private String streetAddress;
    private String postalCode;
    private String city;
    private String country;
    private String workEmail;
    private String telephoneNumber;

    public String getFullLegalName() { return fullLegalName; }
    public void setFullLegalName(String fullLegalName) { this.fullLegalName = fullLegalName; }
    public String getRoleOrTitle() { return roleOrTitle; }
    public void setRoleOrTitle(String roleOrTitle) { this.roleOrTitle = roleOrTitle; }
    public LocalDate getDateOfBirth() { return dateOfBirth; }
    public void setDateOfBirth(LocalDate dateOfBirth) { this.dateOfBirth = dateOfBirth; }
    public String getNationality() { return nationality; }
    public void setNationality(String nationality) { this.nationality = nationality; }
    public String getStreetAddress() { return streetAddress; }
    public void setStreetAddress(String streetAddress) { this.streetAddress = streetAddress; }
    public String getPostalCode() { return postalCode; }
    public void setPostalCode(String postalCode) { this.postalCode = postalCode; }
    public String getCity() { return city; }
    public void setCity(String city) { this.city = city; }
    public String getCountry() { return country; }
    public void setCountry(String country) { this.country = country; }
    public String getWorkEmail() { return workEmail; }
    public void setWorkEmail(String workEmail) { this.workEmail = workEmail; }
    public String getTelephoneNumber() { return telephoneNumber; }
    public void setTelephoneNumber(String telephoneNumber) { this.telephoneNumber = telephoneNumber; }
}
