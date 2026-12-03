# POSIX awk validator and simple burn-rate rule calculator for sre-runbooks-slo (Lite)
BEGIN {
    if (ARGC < 2) {
        print "usage: awk -f burn.awk <slo.yaml> [runbook.md ...]" > "/dev/stderr"
        exit_code = 2
        exit 2
    }
    findings = 0
    exit_code = 0
    obj = -1
     obj_line = 1
    has_good = 0
    has_total = 0
    sli_line = 1
    owner = ""
    owner_line = 1
    window = "30d"
    window_line = 1
}

FNR == 1 {
    if (file_idx > 0 && current_is_md == 1) {
        check_runbook(current_file)
    }
    file_idx++
    current_file = FILENAME
    current_is_md = (FILENAME ~ /\.md$/) ? 1 : 0
    sec_symptom = 0
    sec_impact = 0
    sec_diagnosis = 0
    sec_mitigation = 0
    sec_escalation = 0
    sec_verification = 0
}

current_is_md == 0 {
    line = $0
    sub(/#.*/, "", line)
    if (line ~ /^[[:space:]]*objective:[[:space:]]*/) {
         sub(/^[[:space:]]*objective:[[:space:]]*/, "", line)
        gsub(/["'[:space:]]/, "", line)
        obj = line + 0
        obj_line = FNR
    } else if (line ~ /^[[:space:]]*good:[[:space:]]*/) {
        sub(/^[[:space:]]*good:[[:space:]]*/, "", line)
        gsub(/["'[:space:]]/, "", line)
        if (length(line) > 0) has_good = 1
        sli_line = FNR
    } else if (line ~ /^[[:space:]]*total:[[:space:]]*/) {
        sub(/^[[:space:]]*total:[[:space:]]*/, "", line)
        gsub(/["'[:space:]]/, "", line)
        if (length(line) > 0) has_total = 1
        sli_line = FNR
    } else if (line ~ /^[[:space:]]*window:[[:space:]]*/) {
        sub(/^[[:space:]]*window:[[:space:]]*/, "", line)
        gsub(/["'[:space:]]/, "", line)
        window = line
        window_line = FNR
    } else if (line ~ /^[[:space:]]*owner:[[:space:]]*/) {
        sub(/^[[:space:]]*owner:[[:space:]]*/, "", line)
        gsub(/["'[:space:]]/, "", line)
        owner = line
        owner_line = FNR
    }
}

current_is_md == 1 {
    low = tolower($0)
    if (low ~ /^#+[[:space:]]*(symptom|symptoms|sintoma)/) sec_symptom = 1
    if (low ~ /^#+[[:space:]]*(impact|impacto)/) sec_impact = 1
    if (low ~ /^#+[[:space:]]*(diagnosis|diagnostic|diagnostico)/) sec_diagnosis = 1
    if (low ~ /^#+[[:space:]]*(mitigation|mitigacion)/) sec_mitigation = 1
    if (low ~ /^#+[[:space:]]*(escalation|escalamiento)/) sec_escalation = 1
    if (low ~ /^#+[[:space:]]*(verification|verificacion)/) sec_verification = 1
}

function check_runbook(f) {
    if (!(sec_symptom && sec_impact && sec_diagnosis && sec_mitigation && sec_escalation && sec_verification)) {
        printf "%s:1: SK049-R07 Runbook is missing one or more mandatory sections (symptom, impact, diagnosis, mitigation, escalation, verification)\n", f
        findings++
    }
}

END {
    if (exit_code == 2) exit 2
    if (file_idx > 0 && current_is_md == 1) {
        check_runbook(current_file)
    }
    slo_file = ARGV[1]
    if (obj <= 0 || obj >= 1) {
        printf "%s:%d: SK049-R01 SLO objective %s is outside (0, 1)\n", slo_file, obj_line, obj
        findings++
    }
    if (!has_good || !has_total) {
        printf "%s:%d: SK049-R02 SLI queries must include both good and total\n", slo_file, sli_line
        findings++
    }
    if (window != "7d" && window != "14d" && window != "28d" && window != "30d" && window != "90d") {
        printf "%s:%d: SK049-R03 Unsupported SLO window %s\n", slo_file, window_line, window
        findings++
    }
    low_owner = tolower(owner)
    if (low_owner == "" || low_owner == "tbd" || low_owner == "todo" || low_owner == "none") {
        printf "%s:%d: SK049-R08 Missing responsible owner\n", slo_file, owner_line
        findings++
    }
    if (findings > 0) {
        exit 1
    }
    budget = 1.0 - obj
    printf "# burn_rate_thresholds objective=%.6f budget=%.6f fast_14_4=%.6f slow_6=%.6f ticket_1=%.6f\n", obj, budget, budget * 14.4, budget * 6.0, budget * 1.0
    exit 0
}
