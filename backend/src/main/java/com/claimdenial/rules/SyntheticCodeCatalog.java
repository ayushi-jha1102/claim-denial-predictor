package com.claimdenial.rules;

import java.util.List;
import java.util.Map;
import java.util.Set;

public final class SyntheticCodeCatalog {

    public static final String INSURER_NAME = "AetherHealth Synthetic";

    public record ProcedureInfo(
            String code,
            String description,
            boolean priorAuthRequired,
            Set<String> compatibleDiagnoses
    ) {}

    public record DiagnosisInfo(String code, String description) {}

    public static final List<ProcedureInfo> PROCEDURES = List.of(
            new ProcedureInfo("SYN-1001", "Synthetic Knee Imaging", false, Set.of("SDX-M17")),
            new ProcedureInfo("SYN-2002", "Synthetic Cardiac Stress Panel", true, Set.of("SDX-I20")),
            new ProcedureInfo("SYN-3003", "Synthetic Spine Therapy", true, Set.of("SDX-M54")),
            new ProcedureInfo("SYN-4004", "Synthetic Blood Metabolic Screen", false, Set.of("SDX-E11", "SDX-I20")),
            new ProcedureInfo("SYN-5005", "Synthetic Outpatient Infusion", true, Set.of("SDX-E11", "SDX-J06"))
    );

    public static final List<DiagnosisInfo> DIAGNOSES = List.of(
            new DiagnosisInfo("SDX-M17", "Synthetic Knee Pain"),
            new DiagnosisInfo("SDX-I20", "Synthetic Chest Pain"),
            new DiagnosisInfo("SDX-M54", "Synthetic Back Pain"),
            new DiagnosisInfo("SDX-E11", "Synthetic Metabolic Disorder"),
            new DiagnosisInfo("SDX-J06", "Synthetic Upper Respiratory")
    );

    private static final Map<String, ProcedureInfo> PROCEDURE_MAP = PROCEDURES.stream()
            .collect(java.util.stream.Collectors.toMap(ProcedureInfo::code, p -> p));

    private SyntheticCodeCatalog() {}

    public static boolean requiresPriorAuth(String procedureCode) {
        ProcedureInfo info = PROCEDURE_MAP.get(procedureCode);
        return info != null && info.priorAuthRequired();
    }

    public static boolean isCompatible(String procedureCode, String diagnosisCode) {
        ProcedureInfo info = PROCEDURE_MAP.get(procedureCode);
        return info != null && info.compatibleDiagnoses().contains(diagnosisCode);
    }

    public static boolean isKnownProcedure(String procedureCode) {
        return PROCEDURE_MAP.containsKey(procedureCode);
    }
}
