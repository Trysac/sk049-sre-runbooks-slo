# Hand fix

The factory exhausted its fix budget with the gates still failing; the code was repaired by hand on 2026-12-03.

- Cause: detekt violations (ThrowsCount, LongMethod, complexity), JVM getLines clash, R06 false positive on ticket tier, jqwik range scale
- Fix: added usageError helper, split YamlParser and BurnRateGenerator, narrowed R06 to long-window page tiers, fixed jqwik DoubleRange
- Effort: about 120 minutes.
