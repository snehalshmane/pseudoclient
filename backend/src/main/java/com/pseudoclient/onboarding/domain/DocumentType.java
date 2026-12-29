package com.pseudoclient.onboarding.domain;

public enum DocumentType {
    CERTIFICATE_OF_INCORPORATION(true, "Certificate of incorporation"),
    ARTICLES_OF_ASSOCIATION(false, "Articles of association"),
    IDENTITY_DOCUMENT(true, "Identity document for beneficial owner or authorised signatory");

    private final boolean mandatory;
    private final String label;

    DocumentType(boolean mandatory, String label) {
        this.mandatory = mandatory;
        this.label = label;
    }

    public boolean isMandatory() {
        return mandatory;
    }

    public String getLabel() {
        return label;
    }
}
