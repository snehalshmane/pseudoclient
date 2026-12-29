package com.pseudoclient.onboarding.reference;

import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class ReferenceDataService {

    public record Option(String value, String label) {
    }

    public record ReferenceDataResponse(
            List<Option> euMemberStates,
            List<Option> legalForms,
            List<Option> naceCodes,
            List<Option> nationalities
    ) {
    }

    private static final List<String> EU_STATES = List.of(
            "Austria", "Belgium", "Bulgaria", "Croatia", "Cyprus", "Czechia", "Denmark", "Estonia",
            "Finland", "France", "Germany", "Greece", "Hungary", "Ireland", "Italy", "Latvia",
            "Lithuania", "Luxembourg", "Malta", "Netherlands", "Poland", "Portugal", "Romania",
            "Slovakia", "Slovenia", "Spain", "Sweden"
    );

    private static final List<String> LEGAL_FORMS = List.of(
            "Besloten Vennootschap (B.V.)", "Naamloze Vennootschap (N.V.)",
            "Gesellschaft mit beschränkter Haftung (GmbH)", "Aktiengesellschaft (AG)",
            "Société à responsabilité limitée (SARL)", "Société Anonyme (SA)",
            "Public Limited Company (PLC)", "Private Limited Company (Ltd)",
            "Sociedad de Responsabilidad Limitada (S.L.)", "Sociedad Anónima (S.A.)",
            "Società a responsabilità limitata (S.r.l.)", "Spółka z ograniczoną odpowiedzialnością (Sp. z o.o.)",
            "Svenskt aktiebolag (AB)", "Anpartsselskab (ApS)"
    );

    private static final List<String> NACE_CODES = List.of(
            "49.41 — Freight transport by road (NACE Rev. 2.1)",
            "49.42 — Removal services (NACE Rev. 2.1)",
            "52.24 — Cargo handling (NACE Rev. 2.1)",
            "53.20 — Other postal and courier activities (NACE Rev. 2.1)",
            "46.19 — Agents involved in the sale of a variety of goods (NACE Rev. 2.1)",
            "46.49 — Wholesale of other household goods (NACE Rev. 2.1)",
            "62.01 — Computer programming activities (NACE Rev. 2.1)",
            "62.02 — Computer consultancy activities (NACE Rev. 2.1)",
            "64.19 — Other monetary intermediation (NACE Rev. 2.1)",
            "64.99 — Other financial service activities (NACE Rev. 2.1)",
            "68.20 — Rental and operating of own or leased real estate (NACE Rev. 2.1)",
            "70.22 — Business and other management consultancy activities (NACE Rev. 2.1)",
            "41.20 — Construction of residential and non-residential buildings (NACE Rev. 2.1)",
            "47.11 — Retail sale in non-specialised stores (NACE Rev. 2.1)",
            "35.11 — Production of electricity (NACE Rev. 2.1)"
    );

    private static final List<String> NATIONALITIES = List.of(
            "Austrian", "Belgian", "Bulgarian", "Croatian", "Cypriot", "Czech", "Danish", "Dutch",
            "Estonian", "Finnish", "French", "German", "Greek", "Hungarian", "Irish", "Italian",
            "Latvian", "Lithuanian", "Luxembourgish", "Maltese", "Polish", "Portuguese", "Romanian",
            "Slovak", "Slovenian", "Spanish", "Swedish", "British", "Norwegian", "Swiss",
            "American", "Canadian", "Australian", "Other"
    );

    public ReferenceDataResponse getReferenceData() {
        return new ReferenceDataResponse(
                EU_STATES.stream().map(value -> new Option(value, value)).toList(),
                LEGAL_FORMS.stream().map(value -> new Option(value, value)).toList(),
                NACE_CODES.stream().map(value -> new Option(value, value)).toList(),
                NATIONALITIES.stream().map(value -> new Option(value, value)).toList()
        );
    }
}
