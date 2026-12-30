export interface Option {
  value: string;
  label: string;
}

export interface ReferenceData {
  euMemberStates: Option[];
  legalForms: Option[];
  naceCodes: Option[];
  nationalities: Option[];
}

export interface CorporateEntity {
  legalName: string;
  tradingName?: string | null;
  legalForm: string;
  countryOfIncorporation: string;
  companyRegistrationNumber: string;
  lei?: string | null;
  vatNumber: string;
  registeredStreetAddress: string;
  registeredPostalCode: string;
  registeredCity: string;
  registeredCountry: string;
  naceCode: string;
}

export interface AuthorisedRepresentative {
  fullLegalName: string;
  roleOrTitle: string;
  dateOfBirth: string;
  nationality: string;
  streetAddress: string;
  postalCode: string;
  city: string;
  country: string;
  workEmail: string;
  telephoneNumber: string;
}

export type PepDeclaration = 'Yes' | 'No';

export interface BeneficialOwner {
  id: string;
  fullLegalName: string;
  dateOfBirth: string;
  nationality: string;
  countryOfResidence: string;
  ownershipPercentage: number;
  pepDeclaration: PepDeclaration;
}

export interface BeneficialOwnerPayload {
  fullLegalName: string;
  dateOfBirth: string;
  nationality: string;
  countryOfResidence: string;
  ownershipPercentage: number;
  pepDeclaration: PepDeclaration;
}

export interface SeniorManagingOfficial {
  fullLegalName: string;
  dateOfBirth: string;
  nationality: string;
  countryOfResidence: string;
  roleOrPosition: string;
  pepDeclaration: PepDeclaration;
}

export interface BankingProfileConsent {
  expectedAnnualTurnover: number;
  primaryTransactionCountries: string[];
  sourceOfFunds: string;
  privacyNoticeAcknowledged: boolean;
  dataProcessingConsent: boolean;
}

export type DocumentType =
  | 'CERTIFICATE_OF_INCORPORATION'
  | 'ARTICLES_OF_ASSOCIATION'
  | 'IDENTITY_DOCUMENT';

export interface UploadedDocument {
  type: DocumentType | null;
  originalFileName: string;
  storedFileName: string;
  contentType: string;
  sizeBytes: number;
  uploadedAt: string;
  verified: boolean;
  detectedDocumentType?: string | null;
  stageFiveCarryOverStatus?: string | null;
}

export type SessionStatus = 'IN_PROGRESS' | 'SUBMITTED_FOR_COMPLIANCE_REVIEW';

export interface OnboardingSession {
  sessionId: string;
  currentStage: number;
  status: SessionStatus;
  readOnly: boolean;
  corporateEntity: CorporateEntity | null;
  representative: AuthorisedRepresentative | null;
  noNaturalPersonHolds25Percent: boolean;
  beneficialOwners: BeneficialOwner[];
  combinedOwnershipPercentage: number;
  seniorManagingOfficial: SeniorManagingOfficial | null;
  bankingProfile: BankingProfileConsent | null;
  documents: Partial<Record<DocumentType, UploadedDocument>>;
  applicationReference: string | null;
  submittedAt: string | null;
  assistantInterfaceState: 'Open' | 'Minimised' | 'Closed';
  assistantPrivacyAcknowledged: boolean;
  assistantExtractionConsent: boolean;
  conversationHistory: string[];
  assistantDocuments: Partial<Record<DocumentType, UploadedDocument>>;
  assistantUploads: UploadedDocument[];
  extractionProgressStatus: string;
  activeUploadId: string | null;
  extractionDurationSeconds: string | null;
  detectedDocumentType: string | null;
  carryOverStatus: string | null;
  extractionErrorMessage: string | null;
  populatedFieldsSummary: string[];
  pendingOverwriteRequests: string[];
  skippedFields: string[];
  assistantFilledFields: string[];
}

export interface CreateSessionResponse {
  sessionId: string;
  currentStage: number;
  status: SessionStatus;
}

export interface ConfirmationResponse {
  applicationReference: string;
  applicationStatus: string;
  submittedTimestamp: string;
  readOnly: boolean;
  corporateEntitySummary: string;
  authorisedRepresentativeSummary: string;
  beneficialOwnershipSummary: string;
  expectedAnnualTurnoverSummary: string;
  gdprAcknowledgementsSummary: string;
  supportingDocumentsSummary: string;
}

export type RuleResult = 'Pass' | 'Fail';

export interface RuleOutcome {
  ruleIdentifier: string;
  ruleName: string;
  policyThresholdOrReferenceList: string;
  ruleResult: RuleResult;
  failureReason: string | null;
}

export interface DecisionRecord {
  decisionRecordIdentifier: string;
  applicationReference: string;
  decisionOutcome: string;
  decisionMode: string;
  corporateCustomerIdentifier: string | null;
  decisionTimestamp: string;
  evaluationDurationSeconds: string;
  ruleOutcomes: RuleOutcome[];
  recordLockStatus: string;
}

export interface DecisionOutcomeResponse {
  applicationReference: string;
  applicationStatus: string;
  evaluationState: string;
  corporateCustomerIdentifier: string | null;
  decisionTimestamp: string | null;
  decision: DecisionRecord | null;
  uiMessage?: string | null;
  backendMessage?: string | null;
}

export interface ApiError {
  message: string;
  fieldErrors?: Record<string, string>;
}

export interface StageStep {
  number: number;
  title: string;
}
