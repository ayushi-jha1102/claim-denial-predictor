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

export interface CheckHistoryItem {
  id: number;
  checkedAt: string;
  riskScore: number;
  riskLevel: string;
  passed: boolean;
  findings: RuleFinding[];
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
