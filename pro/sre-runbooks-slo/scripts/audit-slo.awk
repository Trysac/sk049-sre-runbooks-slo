# POSIX awk validator for SK049-R01 .. SK049-R08
BEGIN {
    if (ARGC < 2) {
        print "usage: awk -f audit-slo.awk <slo.yaml> [runbook.md ...]" > "/dev/stderr"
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
    window = "30d"
    window_line = 1
    owner = ""
    owner_line = 1
    alert_count = 0
    in_alerts = 0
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
    raw = $0
    sub(/#.*/, "", raw)
    if (raw ~ /^alerts:[[:space:]]*$/) {
        in_alerts = 1
    } else if (raw ~ /^[^[:space:]]/ && raw !~ /^alerts:/) {
        in_alerts = 0
    }
    if (in_alerts == 1) {
        if (raw ~ /^[[:space:]]*-[[:space:]]*alert:[[:space:]]*/) {
            alert_count++
            line = raw
            sub(/^[[:space:]]*-[[:space:]]*alert:[[:space:]]*/, "", line)
            gsub(/["'[:space:]]/, "", line)
            alert_name[alert_count] = line
            alert_line[alert_count] = FNR
            alert_expr[alert_count] = ""
            alert_sev[alert_count] = ""
            alert_rb[alert_count] = ""
        } else if (alert_count > 0 && raw ~ /^[[:space:]]*expr:[[:space:]]*/) {
            line = raw
            sub(/^[[:space:]]*expr:[[:space:]]*/, "", line)
            alert_expr[alert_count] = line
        } else if (alert_count > 0 && raw ~ /^[[:space:]]*severity:[[:space:]]*/) {
            line = raw
            sub(/^[[:space:]]*severity:[[:space:]]*/, "", line)
            gsub(/["'[:space:]]/, "", line)
            alert_sev[alert_count] = line
        } else if (alert_count > 0 && raw ~ /^[[:space:]]*runbook:[[:space:]]*/) {
            line = raw
            sub(/^[[:space:]]*runbook:[[:space:]]*/, "", line)
            gsub(/["'[:space:]]/, "", line)
            alert_rb[alert_count] = line
        }
    } else {
        line = raw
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
        printf "%s:1: SK049-R07 Runbook is missing mandatory sections\n", f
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
    for (i = 1; i <= alert_count; i++) {
        if (alert_rb[i] == "") {
            printf "%s:%d: SK049-R04 Alert %s is missing a runbook link\n", slo_file, alert_line[i], alert_name[i]
            findings++
        }
        if (alert_expr[i] !~ / and /) {
            printf "%s:%d: SK049-R05 Alert %s uses a static threshold instead of multi-window burn rate\n", slo_file, alert_line[i], alert_name[i]
            findings++
        }
        if ((alert_name[i] ~ /Fast|Slow|Page/) && tolower(alert_sev[i]) != "critical" && tolower(alert_sev[i]) != "page") {
            printf "%s:%d: SK049-R06 Page alert %s has severity %s instead of critical\n", slo_file, alert_line[i], alert_name[i], alert_sev[i]
            findings++
        }
    }
    if (findings > 0) exit 1
    exit 0
}
