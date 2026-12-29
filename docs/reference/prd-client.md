# **PseudoClient corporate client onboarding**

## **1\. Overview**

This specification defines the corporate client onboarding workflow for PseudoClient in the European Union. Authenticated users complete five sequential stages covering entity identity, representation, beneficial ownership, banking profile, data protection consent, and supporting documents in one session for compliance review.

### **1.1 Preconditions**

> * An authentication capability exists that verifies corporate users in a standardised and secure manner before granting access to the PseudoClient onboarding portal.
> * The PseudoClient onboarding portal is configured for the European Union corporate banking region and exposes a five-stage, single-session workflow without draft persistence.
> * Reference lists are maintained in the system for European Union member states, recognised corporate legal forms, NACE Rev. 2.1 industry classifications, and nationalities.
> * A document storage capability is configured to accept and retain PDF, JPEG, and PNG files up to 10 MB per file.
> * An application reference generator is configured to issue unique references in the format PC-EU-YYYY-NNNNNN upon successful submission.
> * The active PseudoClient privacy notice issued under GDPR Article 13 and the explicit data processing consent statement are published in the system.

## **2\. Acceptance criteria**

### **2.1 Basic path**

| ID | Title | Given | When | Then | Messages   |
| :---- | :---- | :---- | :---- | :---- | :---- |
| **AC-01** | Display stage one corporate entity details | The user is authenticated in a standardised and secure manner, AND the user has started a new corporate client onboarding session. | The system presents stage one of the onboarding workflow. | The interface displays the fields specified in Corporate entity details fields (Section 3.1), AND the interface displays all five stages in the progress indicator with stage one active, AND the system prevents backwards navigation from stage one. |  |
| **AC-02** | Complete stage one and advance to stage two | The user is viewing stage one of an active onboarding session, AND the user has entered valid values for all mandatory fields specified in Corporate entity details fields (Section 3.1). | The user chooses to continue to the next stage. | The system validates all values entered on stage one, AND the system retains the stage one values within the active session without saving a draft, AND the interface displays stage two with the fields specified in Authorised representative details fields (Section 3.2). |  |
| **AC-03** | Complete stage two and advance to stage three | The user is viewing stage two of an active onboarding session, AND the user has entered valid values for all mandatory fields specified in Authorised representative details fields (Section 3.2). | The user chooses to continue to the next stage. | The system validates all values entered on stage two, AND the system retains the stage two values within the active session without saving a draft, AND the interface displays stage three with the fields specified in Ultimate beneficial owner fields (Section 3.3). |  |
| **AC-04** | Add a valid beneficial owner entry on stage three | The user is viewing stage three of an active onboarding session, AND the declaration that no natural person holds 25.00% or more ownership or control is not selected, AND fewer than 10 beneficial owner entries exist in the active session. | The user adds a beneficial owner with valid values for every mandatory entry in Ultimate beneficial owner fields (Section 3.3), AND the ownership percentage is between 25.00% and 100.00% inclusive, AND the combined declared ownership including the new entry does not exceed 100.00%. | The system adds the beneficial owner entry to the active session list, AND the system recalculates the combined declared ownership percentage. | **Type:** Information **UI:** Beneficial owner added to the onboarding application. |
| **AC-05** | Complete stage three with beneficial owners and advance to stage four | The user is viewing stage three of an active onboarding session, AND between one and 10 valid beneficial owner entries are recorded with combined ownership not exceeding 100.00%. | The user chooses to continue to the next stage. | The system retains the stage three entries within the active session without saving a draft, AND the interface displays stage four with the fields specified in Banking profile and GDPR consent fields (Section 3.5). |  |
| **AC-06** | Complete stage four and advance to stage five | The user is viewing stage four of an active onboarding session, AND the user has entered valid values for all mandatory fields specified in Banking profile and GDPR consent fields (Section 3.5). | The user chooses to continue to the next stage. | The system validates all banking profile values and confirms both GDPR acknowledgements are selected, AND the system retains the stage four values within the active session without saving a draft, AND the interface displays stage five with the fields specified in Supporting document upload fields (Section 3.6). |  |
| **AC-07** | Upload a valid supporting document on stage five | The user is viewing stage five of an active onboarding session. | The user provides a PDF, JPEG, or PNG file of 10 MB or less for a document item in Supporting document upload fields (Section 3.6). | The system verifies the file format and file size, AND the system records the document as uploaded with the file name and file size within the active session. | **Type:** Information **UI:** Document uploaded and verified. |
| **AC-08** | Submit completed onboarding application and display confirmation | The user is viewing stage five of an active onboarding session, AND stages one to four hold valid session values, AND both mandatory documents specified in Supporting document upload fields (Section 3.6) are uploaded. | The user initiates final submission of the onboarding application. | The system completes submission processing within 5 seconds, AND the system generates a unique application reference in the format PC-EU-YYYY-NNNNNN, AND the system sets the application status to Submitted for compliance review, AND the system records the submission timestamp in dd/MM/yyyy HH:mm:ss format, AND the system locks the submitted application as read-only, AND the interface displays the confirmation view specified in Submission confirmation display fields (Section 3.7). | **Type:** Information **UI:** Your corporate client onboarding application has been submitted for compliance review. |

### **2.2 Alternate paths**

| ID | Title | Given | When | Then | Messages   |
| :---- | :---- | :---- | :---- | :---- | :---- |
| **AC-09** | Navigate back to a previously completed stage | The user is viewing stage two, three, four, or five of an active onboarding session. | The user chooses to return to the previous stage. | The system presents the immediately preceding stage, AND the system displays all values previously entered during the active session, AND the system does not save a draft. |  |
| **AC-10** | Select alternative ownership declaration on stage three | The user is viewing stage three of an active onboarding session. | The user selects the declaration that no natural person holds 25.00% or more ownership or control. | The system updates stage three to display the fields specified in Senior managing official fields (Section 3.4), AND the system removes the requirement to add beneficial owner entries. |  |
| **AC-11** | Complete stage three with a senior managing official | The user is viewing stage three of an active onboarding session, AND the declaration that no natural person holds 25.00% or more ownership or control is selected, AND the user has entered valid values for all mandatory fields specified in Senior managing official fields (Section 3.4). | The user chooses to continue to the next stage. | The system retains the senior managing official details within the active session, AND the interface displays stage four with the fields specified in Banking profile and GDPR consent fields (Section 3.5). |  |
| **AC-12** | Edit an existing beneficial owner entry on stage three | The user is viewing stage three of an active onboarding session, AND at least one beneficial owner entry exists in the active session. | The user updates an existing beneficial owner entry with valid values, AND the updated combined declared ownership does not exceed 100.00%. | The system replaces the previous values for the selected entry, AND the system recalculates the combined declared ownership percentage. | **Type:** Information **UI:** Beneficial owner updated. |
| **AC-13** | Remove a beneficial owner entry on stage three | The user is viewing stage three of an active onboarding session, AND at least one beneficial owner entry exists in the active session. | The user removes an existing beneficial owner entry. | The system deletes the selected entry from the active session list, AND the system recalculates the combined declared ownership percentage. | **Type:** Information **UI:** Beneficial owner removed. |
| **AC-14** | Submit application without optional fields or optional document | The user completes stages one to five with all mandatory values valid, AND the user leaves optional fields in Corporate entity details fields (Section 3.1) blank, AND the user omits the optional Articles of association specified in Supporting document upload fields (Section 3.6). | The user initiates final submission of the onboarding application. | The system accepts the onboarding application without blocking on omitted optional values and the omitted Articles of association document, AND the system generates a unique application reference and sets the status to Submitted for compliance review within 5 seconds. | **Type:** Information **UI:** Your corporate client onboarding application has been submitted for compliance review. |
| **AC-15** | Replace an uploaded supporting document on stage five | The user is viewing stage five of an active onboarding session, AND a document is already uploaded for a document item in Supporting document upload fields (Section 3.6). | The user provides a replacement PDF, JPEG, or PNG file of 10 MB or less for the selected document item. | The system verifies the replacement file format and file size, AND the system replaces the prior file with the newly verified file in the active session. | **Type:** Information **UI:** Document replaced and verified. |
| **AC-16** | Start a new onboarding application after submission | The user is viewing the confirmation view for a submitted application specified in Submission confirmation display fields (Section 3.7). | The user chooses to start a new onboarding application. | The previous submitted application remains stored as read-only, AND the interface displays a blank stage one with the fields specified in Corporate entity details fields (Section 3.1). |  |
| **AC-17** | Sign out during an incomplete onboarding session | The user has an active unsubmitted onboarding session with entered values. | The user chooses to sign out. | The system terminates the authenticated session, AND the system discards all unsubmitted entries because draft saving is not supported. |  |

### **2.3 Validations**

| ID | Title | Given | When | Then | Messages   |
| :---- | :---- | :---- | :---- | :---- | :---- |
| **AC-18** | Block unauthenticated access to onboarding portal | A user is not authenticated in a standardised and secure manner. | The user attempts to access any stage of the corporate client onboarding workflow. | The system denies access to the onboarding workflow, AND the system does not display any fields from Corporate entity details fields (Section 3.1) through Submission confirmation display fields (Section 3.7). | **Type:** Error **UI:** Authentication is required before starting corporate client onboarding. **Back-end:** Unauthenticated access to onboarding portal rejected. |
| **AC-19** | Block modification of a submitted onboarding application | An onboarding application holds the status Submitted for compliance review. | The user attempts to alter any recorded field or supporting document on the submitted application. | The system rejects the modification, AND the submitted application remains unchanged and read-only. | **Type:** Error **UI:** Submitted applications are read-only and cannot be modified. **Back-end:** Modification blocked on read-only submitted application. |
| **AC-20** | Reject blank mandatory field on stage one | The user is viewing stage one of an active onboarding session, AND at least one mandatory field in Corporate entity details fields (Section 3.1) contains no non-space characters. | The user chooses to continue to stage two. | The system prevents progression to stage two, AND the user remains on stage one with previously entered values preserved. | **Type:** Error **UI:** Complete all mandatory corporate entity details before continuing. **Back-end:** Stage one mandatory field missing. |
| **AC-21** | Reject LEI with incorrect character length | The user is viewing stage one of an active onboarding session, AND the user enters a Legal Entity Identifier that does not contain exactly 20 characters. | The user chooses to continue to stage two. | The system prevents progression to stage two, AND the system identifies the Legal Entity Identifier field for correction. | **Type:** Error **UI:** Legal Entity Identifier must contain exactly 20 alphanumeric characters. **Back-end:** LEI length failed 20-character validation. |
| **AC-22** | Reject LEI containing non-alphanumeric characters | The user is viewing stage one of an active onboarding session, AND the user enters a 20-character Legal Entity Identifier containing symbols or spaces. | The user chooses to continue to stage two. | The system prevents progression to stage two, AND the system identifies the Legal Entity Identifier field for correction. | **Type:** Error **UI:** Legal Entity Identifier must contain letters and digits only. **Back-end:** LEI failed alphanumeric character validation. |
| **AC-23** | Reject blank mandatory field on stage two | The user is viewing stage two of an active onboarding session, AND at least one mandatory field in Authorised representative details fields (Section 3.2) contains no non-space characters. | The user chooses to continue to stage three. | The system prevents progression to stage three, AND the user remains on stage two with previously entered values preserved. | **Type:** Error **UI:** Complete all mandatory authorised representative details before continuing. **Back-end:** Stage two mandatory field missing. |
| **AC-24** | Reject invalid date of birth format on stage two | The user is viewing stage two of an active onboarding session, AND the user enters an authorised representative date of birth that does not follow dd/MM/yyyy format. | The user chooses to continue to stage three. | The system prevents progression to stage three, AND the system identifies the date of birth field for correction. | **Type:** Error **UI:** Enter the date of birth in dd/MM/yyyy format. **Back-end:** Authorised representative birth date format invalid. |
| **AC-25** | Reject non-existent calendar date on stage two | The user is viewing stage two of an active onboarding session, AND the user enters an authorised representative date of birth in dd/MM/yyyy format representing a non-existent calendar date. | The user chooses to continue to stage three. | The system prevents progression to stage three, AND the system identifies the date of birth field for correction. | **Type:** Error **UI:** Enter a valid calendar date for the date of birth. **Back-end:** Authorised representative birth date is non-existent. |
| **AC-26** | Reject authorised representative under 18 years old | The user is viewing stage two of an active onboarding session, AND the entered date of birth indicates an age of less than 18 years on the current date. | The user chooses to continue to stage three. | The system prevents progression to stage three, AND the system identifies the date of birth field for correction. | **Type:** Error **UI:** The authorised representative must be at least 18 years old. **Back-end:** Authorised representative below minimum age 18\. |
| **AC-27** | Reject invalid work email format on stage two | The user is viewing stage two of an active onboarding session, AND the user enters a work email address that does not follow a valid email format. | The user chooses to continue to stage three. | The system prevents progression to stage three, AND the system identifies the work email address field for correction. | **Type:** Error **UI:** Enter a valid work email address. **Back-end:** Authorised representative email format invalid. |
| **AC-28** | Reject invalid telephone number format on stage two | The user is viewing stage two of an active onboarding session, AND the user enters a telephone number that does not use international dialling format starting with a plus sign. | The user chooses to continue to stage three. | The system prevents progression to stage three, AND the system identifies the telephone number field for correction. | **Type:** Error **UI:** Enter the telephone number in international format starting with \+. **Back-end:** Authorised representative telephone format invalid. |
| **AC-29** | Reject stage three with no beneficial owners and no declaration | The user is viewing stage three of an active onboarding session, AND the declaration that no natural person holds 25.00% or more ownership or control is not selected, AND zero beneficial owner entries are recorded. | The user chooses to continue to stage four. | The system prevents progression to stage four, AND the user remains on stage three. | **Type:** Error **UI:** Add at least one beneficial owner or declare that no natural person holds 25.00% or more ownership. **Back-end:** Zero beneficial owners without alternative declaration. |
| **AC-30** | Reject adding more than 10 beneficial owners | The user is viewing stage three of an active onboarding session, AND 10 beneficial owner entries are already recorded in the active session. | The user attempts to add an eleventh beneficial owner entry. | The system prevents creation of the eleventh entry, AND the existing 10 entries remain unchanged. | **Type:** Error **UI:** A maximum of 10 beneficial owners can be declared. **Back-end:** Beneficial owner count exceeded limit of 10\. |
| **AC-31** | Reject beneficial owner under 18 years old | The user is viewing stage three of an active onboarding session, AND the entered beneficial owner date of birth indicates an age of less than 18 years on the current date. | The user attempts to save the beneficial owner entry. | The system rejects the beneficial owner entry, AND the active session beneficial owner list remains unchanged. | **Type:** Error **UI:** Each beneficial owner must be at least 18 years old. **Back-end:** Beneficial owner below minimum age 18\. |
| **AC-32** | Reject beneficial owner with ownership below 25.00% | The user is viewing stage three of an active onboarding session. | The user attempts to save a beneficial owner entry with an ownership percentage below 25.00%. | The system rejects the beneficial owner entry, AND the combined declared ownership percentage remains unchanged. | **Type:** Error **UI:** Each declared beneficial owner must hold at least 25.00% ownership or control. **Back-end:** Beneficial owner share below 25.00% minimum. |
| **AC-33** | Reject combined beneficial ownership exceeding 100.00% | The user is viewing stage three of an active onboarding session, AND existing beneficial owner entries hold a combined declared ownership total. | The user attempts to save a beneficial owner entry causing the combined ownership total to exceed 100.00%. | The system rejects the entry change, AND the combined declared ownership percentage remains unchanged. | **Type:** Error **UI:** Combined ownership across all beneficial owners must not exceed 100.00%. **Back-end:** Combined beneficial ownership exceeded 100.00%. |
| **AC-34** | Reject blank mandatory senior managing official field | The user is viewing stage three of an active onboarding session, AND the declaration that no natural person holds 25.00% or more ownership or control is selected, AND at least one mandatory field in Senior managing official fields (Section 3.4) contains no non-space characters. | The user chooses to continue to stage four. | The system prevents progression to stage four, AND the user remains on stage three with previously entered values preserved. | **Type:** Error **UI:** Complete all mandatory senior managing official details before continuing. **Back-end:** Senior managing official mandatory field missing. |
| **AC-35** | Reject senior managing official under 18 years old | The user is viewing stage three of an active onboarding session, AND the declaration that no natural person holds 25.00% or more ownership or control is selected, AND the entered senior managing official date of birth indicates an age of less than 18 years on the current date. | The user chooses to continue to stage four. | The system prevents progression to stage four, AND the system identifies the date of birth field for correction. | **Type:** Error **UI:** The senior managing official must be at least 18 years old. **Back-end:** Senior managing official below minimum age 18\. |
| **AC-36** | Reject expected annual turnover not exceeding 0.00 EUR | The user is viewing stage four of an active onboarding session, AND the user enters an expected annual turnover that does not exceed 0.00 EUR. | The user chooses to continue to stage five. | The system prevents progression to stage five, AND the system identifies the expected annual turnover field for correction. | **Type:** Error **UI:** Expected annual turnover must be greater than 0.00 EUR. **Back-end:** Annual turnover must exceed 0.00 EUR. |
| **AC-37** | Reject source of funds exceeding 500 characters | The user is viewing stage four of an active onboarding session, AND the user enters more than 500 characters in the source of funds field. | The user chooses to continue to stage five. | The system prevents progression to stage five, AND the system identifies the source of funds field for correction. | **Type:** Error **UI:** Source of funds must not exceed 500 characters. **Back-end:** Source of funds exceeded 500 characters. |
| **AC-38** | Reject missing primary transaction country selection | The user is viewing stage four of an active onboarding session, AND no primary transaction country is selected. | The user chooses to continue to stage five. | The system prevents progression to stage five, AND the user remains on stage four. | **Type:** Error **UI:** Select at least one primary transaction country. **Back-end:** Primary transaction country selection is empty. |
| **AC-39** | Reject stage four without privacy notice acknowledgement | The user is viewing stage four of an active onboarding session, AND the GDPR privacy notice acknowledgement is not selected. | The user chooses to continue to stage five. | The system prevents progression to stage five, AND the user remains on stage four. | **Type:** Error **UI:** Acknowledge the GDPR privacy notice before continuing. **Back-end:** GDPR privacy notice acknowledgement missing. |
| **AC-40** | Reject stage four without data processing consent | The user is viewing stage four of an active onboarding session, AND the GDPR data processing consent is not selected. | The user chooses to continue to stage five. | The system prevents progression to stage five, AND the user remains on stage four. | **Type:** Error **UI:** Provide explicit data processing consent before continuing. **Back-end:** GDPR data processing consent missing. |
| **AC-41** | Reject unsupported supporting document file format | The user is viewing stage five of an active onboarding session. | The user attempts to upload a file whose format is not PDF, JPEG, or PNG. | The system rejects the uploaded file, AND the document item remains in the previous state. | **Type:** Error **UI:** Upload files in PDF, JPEG, or PNG format only. **Back-end:** Uploaded file format rejected. |
| **AC-42** | Reject supporting document exceeding 10 MB | The user is viewing stage five of an active onboarding session. | The user attempts to upload a PDF, JPEG, or PNG file larger than 10 MB. | The system rejects the uploaded file, AND the document item remains in the previous state. | **Type:** Error **UI:** Each uploaded file must not exceed 10 MB. **Back-end:** Uploaded file exceeded 10 MB limit. |
| **AC-43** | Reject submission without Certificate of incorporation | The user is viewing stage five of an active onboarding session, AND the mandatory Certificate of incorporation specified in Supporting document upload fields (Section 3.6) is not uploaded. | The user initiates final submission of the onboarding application. | The system blocks submission, AND the application status does not change to Submitted for compliance review. | **Type:** Error **UI:** Upload the Certificate of incorporation before submitting. **Back-end:** Mandatory Certificate of incorporation missing. |
| **AC-44** | Reject submission without mandatory identity document | The user is viewing stage five of an active onboarding session, AND the mandatory identity document specified in Supporting document upload fields (Section 3.6) is not uploaded. | The user initiates final submission of the onboarding application. | The system blocks submission, AND the application status does not change to Submitted for compliance review. | **Type:** Error **UI:** Upload an identity document for a beneficial owner or authorised signatory before submitting. **Back-end:** Mandatory identity document missing. |
| **AC-45** | Handle temporary system failure during submission | The user is viewing stage five of an active onboarding session, AND all five stages contain valid data and mandatory documents. | The user initiates final submission and a temporary system failure prevents completion. | The system does not generate a partial application reference, AND the system preserves all active session entries so the user can retry submission. | **Type:** Error **UI:** Submission failed due to a temporary system error. Retry submitting the application. **Back-end:** Application submission failed during system processing. |
| **AC-46** | Prevent duplicate submission during active processing | The user has initiated final submission on stage five, AND submission processing is still running within the 5-second window. | The user attempts to trigger final submission a second time. | The system ignores the duplicate submission attempt, AND the system issues exactly one application reference for the onboarding application. | **Type:** Error **UI:** Submission is already in progress. Wait for confirmation. **Back-end:** Duplicate onboarding submission attempt blocked. |

## **3\. Field list**

### **3.1 Corporate entity details fields**

| Field | Type | Optionality | Notes   |
| :---- | :---- | :---- | :---- |
| Legal name | Text | Mandatory |  |
| Trading name | Text | Optional | Synonym: Doing business as name. |
| Legal form | Single selection | Mandatory | Selected from European Union recognised legal forms list. |
| Country of incorporation | Single selection | Mandatory | Selected from European Union member states list. |
| Company registration number | Text | Mandatory | Format follows the national commercial registry (e.g., KVK 90000123). |
| Legal Entity Identifier (LEI) | Alphanumeric text | Optional | Exactly 20 alphanumeric characters when provided, aligned with ISO 17442\. |
| EU VAT or Tax Identification Number (TIN) | Alphanumeric text | Mandatory | Synonym: Tax registration identifier. |
| Registered office street address | Text | Mandatory |  |
| Registered office postal code | Text | Mandatory |  |
| Registered office city | Text | Mandatory |  |
| Registered office country | Single selection | Mandatory | Selected from European Union member states list. |
| Industry classification (NACE code) | Single selection | Mandatory | Displayed as code and activity description using NACE Rev. 2.1. |

### **3.2 Authorised representative details fields**

| Field | Type | Optionality | Notes   |
| :---- | :---- | :---- | :---- |
| Full legal name | Text | Mandatory |  |
| Role or title | Text | Mandatory |  |
| Date of birth | Date | Mandatory | Display format: dd/MM/yyyy. Minimum age 18 years on submission date. |
| Nationality | Single selection | Mandatory |  |
| Residential street address | Text | Mandatory |  |
| Residential postal code | Text | Mandatory |  |
| Residential city | Text | Mandatory |  |
| Residential country | Single selection | Mandatory |  |
| Work email address | Email address | Mandatory |  |
| Telephone number | Telephone number | Mandatory | International dialling format starting with a plus sign (e.g., \+31 20 555 0148). |

### **3.3 Ultimate beneficial owner fields**

| Field | Type | Optionality | Notes   |
| :---- | :---- | :---- | :---- |
| No natural person holds 25.00% or more ownership or control | Boolean indicator | Optional | When selected, activates Senior managing official fields (Section 3.4) instead of beneficial owner entries. |
| Full legal name | Text | Mandatory | Captured per entry when one to 10 beneficial owners are declared. |
| Date of birth | Date | Mandatory | Display format: dd/MM/yyyy. Minimum age 18 years on submission date. |
| Nationality | Single selection | Mandatory |  |
| Country of residence | Single selection | Mandatory |  |
| Ownership percentage | Decimal percentage | Mandatory | Display format: two decimal places (e.g., 60.00%). Range 25.00% to 100.00% per entry; combined total must not exceed 100.00%. |
| PEP declaration | Single selection | Mandatory | Synonym: Politically Exposed Person declaration. Accepted values: Yes or No. |

### **3.4 Senior managing official fields**

| Field | Type | Optionality | Notes   |
| :---- | :---- | :---- | :---- |
| Full legal name | Text | Mandatory | Captured only when the alternative ownership declaration in Section 3.3 is selected. |
| Date of birth | Date | Mandatory | Display format: dd/MM/yyyy. Minimum age 18 years on submission date. |
| Nationality | Single selection | Mandatory |  |
| Country of residence | Single selection | Mandatory |  |
| Role or position | Text | Mandatory |  |
| PEP declaration | Single selection | Mandatory | Synonym: Politically Exposed Person declaration. Accepted values: Yes or No. |

### **3.5 Banking profile and GDPR consent fields**

| Field | Type | Optionality | Notes   |
| :---- | :---- | :---- | :---- |
| Expected annual turnover (EUR) | Currency amount | Mandatory | Display format: EUR prefix with two decimal places (e.g., EUR 12,500,000.00). Must exceed 0.00. |
| Primary transaction countries | Multi-selection | Mandatory | Minimum one country selected. |
| Source of funds | Multi-line text | Mandatory | Maximum 500 characters. |
| Privacy notice acknowledgement | Boolean indicator | Mandatory | Confirms receipt of the PseudoClient privacy notice issued under GDPR Article 13\. |
| Data processing consent | Boolean indicator | Mandatory | Records explicit consent for identity verification, compliance screening, and account assessment. |

### **3.6 Supporting document upload fields**

| Field | Type | Optionality | Notes   |
| :---- | :---- | :---- | :---- |
| Certificate of incorporation | File upload | Mandatory | Accepted formats: PDF, JPEG, or PNG. Maximum size: 10 MB. |
| Articles of association | File upload | Optional | Accepted formats: PDF, JPEG, or PNG. Maximum size: 10 MB. |
| Identity document for beneficial owner or authorised signatory | File upload | Mandatory | Accepted formats: PDF, JPEG, or PNG. Maximum size: 10 MB. |

### **3.7 Submission confirmation display fields**

| Field | Type | Optionality | Notes   |
| :---- | :---- | :---- | :---- |
| Application reference | Read-only text | Mandatory | Format: PC-EU-YYYY-NNNNNN (e.g., PC-EU-2026-000148). |
| Application status | Read-only text | Mandatory | Fixed value on submission: Submitted for compliance review. |
| Submitted timestamp | Read-only timestamp | Mandatory | Display format: dd/MM/yyyy HH:mm:ss. |
| Corporate entity summary | Read-only text | Mandatory | Shows legal name, country of incorporation, and company registration number. |
| Authorised representative summary | Read-only text | Mandatory | Shows full legal name, role or title, and work email address. |
| Beneficial ownership declaration summary | Read-only text | Mandatory | Shows count of declared beneficial owners, combined ownership percentage, and PEP declaration summary. |
| Expected annual turnover summary | Read-only text | Mandatory | Shows expected annual turnover in EUR and selected primary transaction countries. |
| GDPR acknowledgements summary | Read-only text | Mandatory | Confirms privacy notice acknowledgement and explicit data processing consent. |
| Supporting documents summary | Read-only text | Mandatory | Shows count of uploaded mandatory documents and verified file names. |

## **4\. Examples**

### **4.1 End-to-end corporate onboarding submission example**

Context: An authenticated user completes all five stages using illustrative prototype data for Nordic Freight Holdings B.V., omits the optional Articles of association document, and submits the application for compliance review.

| Item | Before state | After state   |
| :---- | :---- | :---- |
| **Application status** | No active application submitted | Submitted for compliance review (read-only) |
| **Application reference** | Not generated | PC-EU-2026-000148 |
| **Submitted timestamp** | Not recorded | 28/12/2026 14:15:32 |
| **Stage one corporate entity** | Blank | Nordic Freight Holdings B.V. (trading as Nordic Freight), Besloten Vennootschap (B.V.), Netherlands, KVK 90000123, LEI 549300EXAMPLEDEMO032, EU VAT NL800000001B01, Herengracht 250, 1016 BV Amsterdam, Netherlands, NACE 49.41 — Freight transport by road (NACE Rev. 2.1) |
| **Stage two authorised representative** | Blank | Clara Lindholm, Managing Director, born 14/06/1984, German nationality, Keizersgracht 400, 1016 GC Amsterdam, Netherlands, c.lindholm@nordicfreight.example, \+31 20 555 0148 |
| **Stage three beneficial owners** | Zero entries; alternative declaration not selected | Two entries totalling 90.00%: Henrik Lindholm (born 22/03/1978, Dutch, Netherlands, 60.00%, PEP: No) and Sofia Weber (born 09/11/1981, German, Germany, 30.00%, PEP: No) |
| **Stage four banking profile and GDPR consent** | Blank; acknowledgements not selected | EUR 12,500,000.00; Netherlands, Germany, France, Belgium; Commercial road freight and cross-border logistics contract revenue generated within the European Union.; both GDPR acknowledgements selected |
| **Stage five supporting documents** | Zero files uploaded | Certificate of incorporation: certificate-of-incorporation.pdf (2.4 MB, verified); Articles of association: omitted (optional); Identity document: signatory-identity-document.png (3.8 MB, verified) |

### **4.2 Prototype interface reference map**

| Workflow stage | Prototype file name | Corresponding field list   |
| :---- | :---- | :---- |
| Stage one: Corporate entity details | Client onboarding \- Stage 1.png | Corporate entity details fields (Section 3.1) |
| Stage two: Authorised representative details | Client onboarding \- Stage 2.png | Authorised representative details fields (Section 3.2) |
| Stage three: Ultimate beneficial owners | Client onboarding \- Stage 3.png | Ultimate beneficial owner fields (Section 3.3) and Senior managing official fields (Section 3.4) |
| Stage four: Banking profile and data protection consent | Client onboarding \- Stage 4.png | Banking profile and GDPR consent fields (Section 3.5) |
| Stage five: Supporting document upload | Client onboarding \- Stage 5.png | Supporting document upload fields (Section 3.6) |
| Confirmation: Onboarding application submitted | Client onboarding \- Final confirmation.png | Submission confirmation display fields (Section 3.7) |

PseudoClient corporate client onboarding \| Version 1.0 \| Confidential \| Copyright 2026 Thoughtworks