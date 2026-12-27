export interface Patient {
  id: number;
  memberId: string;
  fullName: string;
  dob: string;
}

export interface ProcedureInfo {
  code: string;
  description: string;
  priorAuthRequired: boolean;
  compatibleDiagnoses: string[];
}

export interface DiagnosisInfo {
  code: string;
  description: string;
}

export interface ReferenceCodes {
  insurer: string;
  procedures: ProcedureInfo[];
  diagnoses: DiagnosisInfo[];
}

export interface RuleFinding {
  ruleCode: string;
  denialReason: string;
  severity: string;
  scoreImpact: number;
  message: string;
  field: string;
}

export interface ShapFactor {
  feature: string;
  displayName: string;
  featureValue: number;
  shapValue: number;
  direction: 'INCREASES_RISK' | 'DECREASES_RISK' | string;
}

export interface PolicyCitation {
  policyId: string;
  title: string;
  category: string;
  content: string;
  similarity: number;
}

export interface ModelMetrics {
  threshold: number;
  val_recall: number;
  val_precision: number;
  test_recall: number;
  test_precision: number;
  test_size: number;
  test_positive_rate: number;
}

export interface MlAnalysis {
  available: boolean;
  fallbackReason: string | null;
  riskScore: number | null;
  probability: number | null;
  threshold: number | null;
  flagged: boolean | null;
  riskLevel: string | null;
  topShapFactors: ShapFactor[];
  policyCitations: PolicyCitation[];
  explanation: string | null;
  explanationMode: 'LIVE' | 'MOCK' | 'FALLBACK' | 'NOT_FLAGGED' | 'ML_UNAVAILABLE' | string;
  vectorStoreBackend: string | null;
  modelMetrics: ModelMetrics | null;
}

export interface CheckHistoryItem {
  id: number;
  checkedAt: string;
  riskScore: number;
  riskLevel: string;
  passed: boolean;
  findings: RuleFinding[];
  scoringStatus?: string;
  mlAnalysis?: MlAnalysis | null;
  checkedBy: string;
}

export interface Claim {
  id: number;
  claimNumber: string;
  patientId: number;
  patientName: string;
  memberId: string;
  procedureCode: string;
  diagnosisCode: string;
  serviceDate: string;
  amountCents: number;
  providerNpi: string;
  status: string;
  latestScore: number;
  latestRiskLevel: string;
  createdAt: string;
  updatedAt: string;
  latestFindings: RuleFinding[];
  scoringStatus?: string;
  mlAnalysis?: MlAnalysis | null;
  checkHistory: CheckHistoryItem[];
}

export interface ClaimRequest {
  patientId: number;
  procedureCode: string;
  diagnosisCode: string;
  serviceDate: string;
  amountCents: number;
  providerNpi: string;
}

export interface AuthUser {
  username: string;
  displayName: string;
}
