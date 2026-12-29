# **PseudoClient agent for client onboarding decision**

## **1\. Overview**

This specification defines the PseudoClient agent for client onboarding decision in the European Union. Triggered automatically when a corporate onboarding application enters Submitted for compliance review, the agent evaluates six bank policy rules without human intervention and automatically converts the customer to Active or Rejected.

### **1.1 Preconditions**

> * The five-stage PseudoClient corporate client onboarding workflow exists as defined in the separate specification covering corporate client onboarding, producing read-only submitted applications with status Submitted for compliance review and unique references in the format PC-EU-YYYY-NNNNNN.  
> * An automatic event-driven trigger capability exists to invoke the agent immediately when a corporate onboarding application transitions to status Submitted for compliance review.  
> * Configured bank policy reference lists are maintained in the system for European Union member states, prohibited NACE Rev. 2.1 industry sectors, and sanctioned and high-risk jurisdictions.  
> * A corporate customer identifier generator is configured to issue unique identifiers in the format PC-CUST-YYYY-NNNNNN upon automated conversion to status Active.  
> * An execution timer and concurrency guard exist to enforce a 5-minute (300.00-second) evaluation limit per application and prevent duplicate concurrent evaluations.  
> * A read-only decision storage capability and customer outcome display capability exist to retain immutable decision records and present Active and Rejected outcomes to authenticated customers.

## **2\. Acceptance criteria**

### **2.1 Basic path**

| ID | Title | Given | When | Then | Messages   |
| :---- | :---- | :---- | :---- | :---- | :---- |
| **AC-01** | Trigger onboarding decision agent automatically upon stage five submission | A corporate client onboarding application completes stage five submission and enters status Submitted for compliance review, AND no onboarding decision evaluation is currently running for the submitted application. | The event-driven submission trigger invokes the PseudoClient agent for client onboarding decision with the inputs specified in Decision trigger and application input fields (Section 3.1). | The decision agent initiates automated policy evaluation immediately without manual intervention, AND the decision agent acquires the per-application concurrency lock and starts the 5-minute (300.00-second) evaluation timer. | **Type:** Information **UI:** Automated onboarding decision evaluation started. |
| **AC-02** | Evaluate all six bank policy rules against submitted onboarding data | An automated onboarding decision evaluation is active for a submitted application. | The decision agent inspects the submitted onboarding fields, stage four GDPR acknowledgements, and stage five supporting documents against the configured bank policy reference lists. | The decision agent evaluates all six rules specified in Bank policy rule evaluation fields (Section 3.2) covering EU incorporation and domicile (POL-01), no Politically Exposed Persons (POL-02), turnover ceiling of EUR 50,000,000.00 (POL-03), permitted industry sector (POL-04), permitted transaction geographies (POL-05), and completeness and verified documents (POL-06), AND the decision agent records Pass and Fail outcomes for every rule individually without halting after a single check. |  |
| **AC-03** | Convert customer to Active automatically when all six policy rules pass | An automated onboarding decision evaluation finishes within 5 minutes, AND all six policy rules POL-01 through POL-06 specified in Bank policy rule evaluation fields (Section 3.2) evaluate to Pass. | The decision agent finalises the automated onboarding decision without a human approval gate. | The decision agent transitions the application status from Submitted for compliance review to Active, AND the decision agent generates a unique corporate customer identifier in the format PC-CUST-YYYY-NNNNNN, AND the decision agent records the decision timestamp in dd/MM/yyyy HH:mm:ss format and populates all fields specified in Onboarding decision record fields (Section 3.3). | **Type:** Information **UI:** Your corporate client onboarding application has been approved and your account status is now Active. |
| **AC-04** | Lock completed Active decision record as read-only | The decision agent has converted the corporate client onboarding application to status Active. | The decision agent stores the decision record specified in Onboarding decision record fields (Section 3.3). | The system locks the stored decision record and per-rule outcomes as read-only, AND the decision agent releases the per-application concurrency lock. |  |
| **AC-05** | Display Active confirmation and customer identifier to authenticated customer | The corporate client onboarding application holds status Active, AND the corporate user is authenticated in a standardised and secure manner. | The authenticated customer views the onboarding application status. | The interface displays the confirmation fields specified in Customer decision outcome display fields (Section 3.4) including status Active, the unique corporate customer identifier in format PC-CUST-YYYY-NNNNNN, and the decision timestamp in dd/MM/yyyy HH:mm:ss format. | **Type:** Information **UI:** Your corporate client account is Active. |
| **AC-06** | Complete automated evaluation and status transition within 5 minutes | A corporate client onboarding application enters status Submitted for compliance review. | The decision agent executes automated policy evaluation under standard operating conditions. | The decision agent completes all six policy rule checks, records the immutable decision record, and updates the application status within 5 minutes (300.00 seconds) of stage five submission, AND the recorded evaluation duration does not exceed 300.00 seconds. |  |
| **AC-07** | Pass POL-03 when expected annual turnover equals exactly EUR 50,000,000.00 | An automated onboarding decision evaluation is active for a submitted application, AND the submitted Expected annual turnover (EUR) equals exactly EUR 50,000,000.00. | The decision agent evaluates rule POL-03 specified in Bank policy rule evaluation fields (Section 3.2). | The decision agent assigns Pass to rule POL-03. |  |
| **AC-08** | Pass POL-06 when optional onboarding fields and optional document are omitted | An automated onboarding decision evaluation is active for a submitted application, AND all mandatory onboarding fields, both stage four GDPR acknowledgements, and both mandatory stage five supporting documents are present and verified, AND optional fields and the optional Articles of association document are omitted. | The decision agent evaluates rule POL-06 specified in Bank policy rule evaluation fields (Section 3.2). | The decision agent assigns Pass to rule POL-06 without penalising omitted optional items. |  |

### **2.2 Alternate paths**

| ID | Title | Given | When | Then | Messages   |
| :---- | :---- | :---- | :---- | :---- | :---- |
| **AC-09** | Evaluate POL-02 using senior managing official when alternative declaration is selected | An automated onboarding decision evaluation is active for a submitted application, AND the stage three alternative ownership declaration is selected and a senior managing official is recorded with PEP declaration set to No. | The decision agent evaluates rule POL-02 specified in Bank policy rule evaluation fields (Section 3.2). | The decision agent evaluates the senior managing official PEP declaration instead of beneficial owner entries, AND the decision agent assigns Pass to rule POL-02. |  |
| **AC-10** | Reject application automatically when POL-01 EU incorporation and domicile fails | An automated onboarding decision evaluation finishes within 5 minutes, AND Country of incorporation is outside the configured European Union member states list. | The decision agent finalises the automated onboarding decision without human intervention. | The decision agent assigns Fail to rule POL-01 with a plain-language reason, AND the decision agent transitions application status to Rejected and generates zero corporate customer identifier, AND the decision agent locks the decision record specified in Onboarding decision record fields (Section 3.3) as read-only. | **Type:** Warning **UI:** Your corporate client onboarding application has been rejected because it did not meet bank onboarding policy rules. **Back-end:** Application rejected under automated policy rule POL-01. |
| **AC-11** | Reject application automatically when registered office country fails POL-01 | An automated onboarding decision evaluation finishes within 5 minutes, AND Registered office country is outside the configured European Union member states list. | The decision agent finalises the automated onboarding decision without human intervention. | The decision agent assigns Fail to rule POL-01 with a plain-language reason, AND the decision agent transitions application status to Rejected and generates zero corporate customer identifier, AND the decision agent locks the decision record specified in Onboarding decision record fields (Section 3.3) as read-only. | **Type:** Warning **UI:** Your corporate client onboarding application has been rejected because it did not meet bank onboarding policy rules. **Back-end:** Application rejected under automated policy rule POL-01. |
| **AC-12** | Reject application automatically when POL-02 detects a Politically Exposed Person | An automated onboarding decision evaluation finishes within 5 minutes, AND at least one declared beneficial owner holds PEP declaration set to Yes. | The decision agent finalises the automated onboarding decision without human intervention. | The decision agent assigns Fail to rule POL-02 with a plain-language reason, AND the decision agent transitions application status to Rejected and generates zero corporate customer identifier, AND the decision agent locks the decision record specified in Onboarding decision record fields (Section 3.3) as read-only. | **Type:** Warning **UI:** Your corporate client onboarding application has been rejected because it did not meet bank onboarding policy rules. **Back-end:** Application rejected under automated policy rule POL-02. |
| **AC-13** | Reject application automatically when POL-02 detects a senior managing official PEP | An automated onboarding decision evaluation finishes within 5 minutes, AND the stage three alternative ownership declaration is selected and the senior managing official holds PEP declaration set to Yes. | The decision agent finalises the automated onboarding decision without human intervention. | The decision agent assigns Fail to rule POL-02 with a plain-language reason, AND the decision agent transitions application status to Rejected and generates zero corporate customer identifier, AND the decision agent locks the decision record specified in Onboarding decision record fields (Section 3.3) as read-only. | **Type:** Warning **UI:** Your corporate client onboarding application has been rejected because it did not meet bank onboarding policy rules. **Back-end:** Application rejected under automated policy rule POL-02. |
| **AC-14** | Reject application automatically when POL-03 turnover exceeds EUR 50,000,000.00 | An automated onboarding decision evaluation finishes within 5 minutes, AND the submitted Expected annual turnover (EUR) exceeds EUR 50,000,000.00. | The decision agent finalises the automated onboarding decision without human intervention. | The decision agent assigns Fail to rule POL-03 with a plain-language reason stating the EUR 50,000,000.00 threshold, AND the decision agent transitions application status to Rejected and generates zero corporate customer identifier, AND the decision agent locks the decision record specified in Onboarding decision record fields (Section 3.3) as read-only. | **Type:** Warning **UI:** Your corporate client onboarding application has been rejected because it did not meet bank onboarding policy rules. **Back-end:** Application rejected under automated policy rule POL-03. |
| **AC-15** | Reject application automatically when POL-04 detects a prohibited industry sector | An automated onboarding decision evaluation finishes within 5 minutes, AND the submitted Industry classification (NACE code) appears on the bank configured prohibited-sectors list. | The decision agent finalises the automated onboarding decision without human intervention. | The decision agent assigns Fail to rule POL-04 with a plain-language reason, AND the decision agent transitions application status to Rejected and generates zero corporate customer identifier, AND the decision agent locks the decision record specified in Onboarding decision record fields (Section 3.3) as read-only. | **Type:** Warning **UI:** Your corporate client onboarding application has been rejected because it did not meet bank onboarding policy rules. **Back-end:** Application rejected under automated policy rule POL-04. |
| **AC-16** | Reject application automatically when POL-05 detects a sanctioned jurisdiction | An automated onboarding decision evaluation finishes within 5 minutes, AND at least one country selected in Primary transaction countries appears on the bank configured sanctioned and high-risk jurisdiction list. | The decision agent finalises the automated onboarding decision without human intervention. | The decision agent assigns Fail to rule POL-05 with a plain-language reason, AND the decision agent transitions application status to Rejected and generates zero corporate customer identifier, AND the decision agent locks the decision record specified in Onboarding decision record fields (Section 3.3) as read-only. | **Type:** Warning **UI:** Your corporate client onboarding application has been rejected because it did not meet bank onboarding policy rules. **Back-end:** Application rejected under automated policy rule POL-05. |
| **AC-17** | Reject application automatically when POL-06 completeness and document check fails | An automated onboarding decision evaluation finishes within 5 minutes, AND at least one mandatory field, mandatory stage four GDPR acknowledgement, and mandatory verified stage five document requirement checked by POL-06 is missing. | The decision agent finalises the automated onboarding decision without human intervention. | The decision agent assigns Fail to rule POL-06 with a plain-language reason identifying the missing item, AND the decision agent transitions application status to Rejected and generates zero corporate customer identifier, AND the decision agent locks the decision record specified in Onboarding decision record fields (Section 3.3) as read-only. | **Type:** Warning **UI:** Your corporate client onboarding application has been rejected because it did not meet bank onboarding policy rules. **Back-end:** Application rejected under automated policy rule POL-06. |
| **AC-18** | Record every failed rule and display rejection reasons on multiple breaches | An automated onboarding decision evaluation finishes within 5 minutes, AND at least two policy rules specified in Bank policy rule evaluation fields (Section 3.2) evaluate to Fail. | The decision agent finalises the automated rejection and the authenticated customer views the application status. | The decision agent transitions application status to Rejected with zero corporate customer identifier, AND the decision record specified in Onboarding decision record fields (Section 3.3) lists every failed rule identifier and plain-language reason, AND the interface displays status Rejected, the decision timestamp, and every failed rule identifier and plain-language reason specified in Customer decision outcome display fields (Section 3.4). | **Type:** Warning **UI:** Your corporate client onboarding application has been rejected. Review the listed policy reasons. **Back-end:** Application rejected on multiple automated policy rules. |

### **2.3 Validations**

| ID | Title | Given | When | Then | Messages   |
| :---- | :---- | :---- | :---- | :---- | :---- |
| **AC-19** | Keep agent inactive for unsubmitted onboarding sessions | A corporate client onboarding session is in progress across stages one to five without stage five final submission. | The user enters data and navigates between onboarding stages. | The PseudoClient agent for client onboarding decision remains inactive, AND the system creates zero decision records and zero corporate customer identifiers. |  |
| **AC-20** | Abort cleanly when evaluation duration exceeds 5 minutes | An automated onboarding decision evaluation is active for an application in status Submitted for compliance review, AND elapsed evaluation time exceeds 5 minutes (300.00 seconds) before completion. | The execution timer enforces the 5-minute duration limit. | The decision agent terminates evaluation cleanly, AND the application status remains unchanged at Submitted for compliance review with zero corporate customer identifier generated and zero partial decision record saved, AND the decision agent releases the per-application concurrency lock. | **Type:** Error **UI:** Automated onboarding decision evaluation exceeded the 5-minute time limit. Application remains Submitted for compliance review. **Back-end:** Onboarding decision evaluation timed out after 300 seconds. |
| **AC-21** | Preserve status and release lock on temporary system failure | An automated onboarding decision evaluation is active for an application in status Submitted for compliance review. | A temporary system failure prevents completion of policy evaluation. | The decision agent aborts evaluation cleanly, AND the application status remains unchanged at Submitted for compliance review with zero corporate customer identifier generated and zero partial decision record saved, AND the decision agent releases the per-application concurrency lock. | **Type:** Error **UI:** Automated onboarding decision evaluation failed due to a temporary system error. Application remains Submitted for compliance review. **Back-end:** Onboarding decision evaluation failed due to system error. |
| **AC-22** | Abort cleanly when bank policy reference lists are unavailable | An automated onboarding decision evaluation is triggered for an application in status Submitted for compliance review, AND at least one required bank policy reference list is unavailable. | The decision agent attempts to load the bank policy reference lists. | The decision agent aborts evaluation without deciding the application, AND the application status remains unchanged at Submitted for compliance review with zero corporate customer identifier generated, AND the decision agent releases the per-application concurrency lock. | **Type:** Error **UI:** Required bank policy reference lists are unavailable. Application remains Submitted for compliance review. **Back-end:** Bank policy reference list unavailable during evaluation. |
| **AC-23** | Ignore duplicate decision trigger while evaluation is running | An automated onboarding decision evaluation is already running for a submitted application. | A duplicate submission event attempts to trigger evaluation for the identical application reference. | The decision agent ignores the duplicate trigger, AND the currently running evaluation continues uninterrupted and produces exactly one decision record. | **Type:** Error **UI:** Onboarding decision evaluation is already in progress for the application. **Back-end:** Duplicate concurrent onboarding decision trigger blocked. |
| **AC-24** | Ignore duplicate decision trigger for an already Active application | A corporate client onboarding application already holds status Active with an assigned corporate customer identifier. | A duplicate event attempts to trigger the decision agent for the identical application reference. | The decision agent ignores the duplicate trigger, AND the existing Active status, corporate customer identifier, and read-only decision record remain unchanged. | **Type:** Error **UI:** The onboarding application has already been decided as Active. **Back-end:** Decision trigger ignored for already Active application. |
| **AC-25** | Ignore duplicate decision trigger for an already Rejected application | A corporate client onboarding application already holds status Rejected. | A duplicate event attempts to trigger the decision agent for the identical application reference. | The decision agent ignores the duplicate trigger, AND the existing Rejected status and read-only decision record remain unchanged. | **Type:** Error **UI:** The onboarding application has already been decided as Rejected. **Back-end:** Decision trigger ignored for already Rejected application. |
| **AC-26** | Block modification of a read-only Active decision record | An automated onboarding decision record holds decision outcome Active. | An attempt is made to alter the stored decision outcome, corporate customer identifier, and per-rule evaluation findings. | The system rejects the modification, AND the stored Active decision record remains unchanged and read-only. | **Type:** Error **UI:** Completed onboarding decision records are read-only and cannot be modified. **Back-end:** Modification blocked on read-only Active decision record. |
| **AC-27** | Block modification of a read-only Rejected decision record | An automated onboarding decision record holds decision outcome Rejected. | An attempt is made to alter the stored decision outcome, failed rule reasons, and per-rule evaluation findings. | The system rejects the modification, AND the stored Rejected decision record remains unchanged and read-only. | **Type:** Error **UI:** Completed onboarding decision records are read-only and cannot be modified. **Back-end:** Modification blocked on read-only Rejected decision record. |

## **3\. Field list**

### **3.1 Decision trigger and application input fields**

| Field | Type | Optionality | Notes   |
| :---- | :---- | :---- | :---- |
| Application reference | Alphanumeric text | Mandatory | Format: PC-EU-YYYY-NNNNNN (from completed stage five submission). |
| Trigger event timestamp | Timestamp | Mandatory | Display format: dd/MM/yyyy HH:mm:ss. |
| Incoming application status | Single value | Mandatory | Required incoming value: Submitted for compliance review. |
| Corporate entity details | Structured record | Mandatory | Includes Country of incorporation, Registered office country, Industry classification (NACE code), and mandatory stage one fields. |
| Ownership and PEP declarations | Structured record | Mandatory | Beneficial owner list (one to 10 entries) or senior managing official record when alternative ownership declaration is selected, including PEP declaration. |
| Banking profile and GDPR acknowledgements | Structured record | Mandatory | Includes Expected annual turnover (EUR), Primary transaction countries, Privacy notice acknowledgement, and Data processing consent. |
| Supporting documents record | Structured record | Mandatory | Includes verified Certificate of incorporation, verified Identity document for beneficial owner or authorised signatory, and optional Articles of association. |

### **3.2 Bank policy rule evaluation fields**

| Field | Type | Optionality | Notes   |
| :---- | :---- | :---- | :---- |
| Rule identifier | Alphanumeric text | Mandatory | Fixed identifiers: POL-01, POL-02, POL-03, POL-04, POL-05, POL-06. |
| Rule name | Text | Mandatory | POL-01: EU incorporation and domicile; POL-02: No Politically Exposed Persons; POL-03: Turnover ceiling; POL-04: Permitted industry sector; POL-05: Permitted transaction geographies; POL-06: Completeness and verified documents. |
| Policy threshold or reference list | Text | Mandatory | POL-01: EU member states list; POL-02: PEP declaration equals No; POL-03: Maximum EUR 50,000,000.00; POL-04: Prohibited NACE Rev. 2.1 sectors list; POL-05: Sanctioned and high-risk jurisdictions list; POL-06: Mandatory fields, stage four GDPR acknowledgements, and both mandatory verified stage five documents. |
| Rule result | Single value | Mandatory | Accepted values: Pass, Fail. |
| Rule failure reason | Text | Optional | Plain-language explanation populated whenever Rule result is Fail. |

### **3.3 Onboarding decision record fields**

| Field | Type | Optionality | Notes   |
| :---- | :---- | :---- | :---- |
| Decision record identifier | Alphanumeric text | Mandatory | Unique sequential decision identifier (e.g., PC-DEC-2026-000148). |
| Application reference | Alphanumeric text | Mandatory | Links decision record to submitted onboarding application (PC-EU-YYYY-NNNNNN). |
| Decision outcome | Single value | Mandatory | Accepted values: Active, Rejected. |
| Decision mode | Single value | Mandatory | Fixed value: Fully automated (no human review gate). |
| Corporate customer identifier | Alphanumeric text | Optional | Format: PC-CUST-YYYY-NNNNNN. Generated only when Decision outcome is Active; blank when Rejected. |
| Decision timestamp | Timestamp | Mandatory | Display format: dd/MM/yyyy HH:mm:ss. |
| Evaluation duration (seconds) | Decimal number | Mandatory | Display format: two decimal places (e.g., 4.82). Maximum: 300.00. |
| Per-rule evaluation outcomes | Read-only list | Mandatory | Stores all six entries from Bank policy rule evaluation fields (Section 3.2). |
| Record lock status | Single value | Mandatory | Fixed value after completion: Read-only. |

### **3.4 Customer decision outcome display fields**

| Field | Type | Optionality | Notes   |
| :---- | :---- | :---- | :---- |
| Application reference | Read-only text | Mandatory | Format: PC-EU-YYYY-NNNNNN. |
| Application status | Read-only text | Mandatory | Displays Active or Rejected. |
| Corporate customer identifier | Read-only text | Optional | Displayed when Application status is Active (format: PC-CUST-YYYY-NNNNNN). |
| Decision timestamp | Read-only timestamp | Mandatory | Display format: dd/MM/yyyy HH:mm:ss. |
| Rejection policy reasons | Read-only list | Optional | Displayed when Application status is Rejected; lists every failed rule identifier and plain-language reason. |

## **4\. Examples**

### **4.1 Automated approval and conversion to Active**

Context: Illustrative example using prototype data for Nordic Freight Holdings B.V. Stage five submission triggers the decision agent automatically; all six bank policy rules pass without human review.

| Item | Before state | After state   |
| :---- | :---- | :---- |
| **Application reference** | PC-EU-2026-000148 (Nordic Freight Holdings B.V.) | PC-EU-2026-000148 |
| **Application status** | Submitted for compliance review | Active (converted automatically with zero human review gate) |
| **Evaluation duration (seconds)** | Not measured | 4.82 (within 300.00-second limit) |
| **POL-01 EU incorporation and domicile** | Pending | Pass — Country of incorporation Netherlands and Registered office country Netherlands are European Union member states |
| **POL-02 No Politically Exposed Persons** | Pending | Pass — All declared beneficial owners have PEP declaration set to No |
| **POL-03 Turnover ceiling** | Pending | Pass — Expected annual turnover EUR 12,500,000.00 does not exceed EUR 50,000,000.00 |
| **POL-04 Permitted industry sector** | Pending | Pass — NACE code H.49.41 Freight transport by road is not on the prohibited-sectors list |
| **POL-05 Permitted transaction geographies** | Pending | Pass — Netherlands, Germany, and Belgium are not on the sanctioned and high-risk jurisdiction list |
| **POL-06 Completeness and verified documents** | Pending | Pass — All mandatory fields, both stage four GDPR acknowledgements, and both verified mandatory stage five documents are present |
| **Corporate customer identifier** | Not assigned | PC-CUST-2026-000148 |
| **Decision timestamp and lock status** | Not recorded | 29/12/2026 15:10:05; decision record PC-DEC-2026-000148 locked Read-only |

### **4.2 Automated rejection on multiple policy rule breaches**

Context: Illustrative applicant submits an application where a beneficial owner has PEP declaration set to Yes and Expected annual turnover equals EUR 75,000,000.00.

| Item | Before state | After state   |
| :---- | :---- | :---- |
| **Application reference** | PC-EU-2026-000149 (illustrative applicant) | PC-EU-2026-000149 |
| **Application status** | Submitted for compliance review | Rejected (decided automatically with zero human review gate) |
| **POL-01, POL-04, POL-05, POL-06** | Pending | Pass |
| **POL-02 No Politically Exposed Persons** | Pending | Fail — Declared beneficial owner holds PEP declaration set to Yes |
| **POL-03 Turnover ceiling** | Pending | Fail — Expected annual turnover EUR 75,000,000.00 exceeds the EUR 50,000,000.00 automated onboarding limit |
| **Corporate customer identifier** | Not assigned | None generated |
| **Customer display outcome** | Submitted for compliance review | Status: Rejected; Decision timestamp: 29/12/2026 15:14:22; Rejection policy reasons list both POL-02 and POL-03 plain-language reasons |

### **4.3 Evaluation timeout after 5 minutes**

Context: Automated policy evaluation exceeds the 5-minute (300.00-second) processing duration limit before completing.

| Item | Before state | After state   |
| :---- | :---- | :---- |
| **Application reference** | PC-EU-2026-000150 | PC-EU-2026-000150 |
| **Elapsed evaluation time** | 0.00 seconds | 300.00-second limit exceeded |
| **Application status** | Submitted for compliance review | Submitted for compliance review (unchanged; zero partial status transition) |
| **Corporate customer identifier** | Not assigned | None generated |
| **Decision record and concurrency lock** | Lock active | Zero partial decision record created; concurrency lock released cleanly |

PseudoClient agent for client onboarding decision \| Version 1.0 \| Confidential \| Copyright 2026 Thoughtworks