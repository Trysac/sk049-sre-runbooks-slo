# Process log: sk049

Written from the factory ledger; the last gate rounds were repaired by hand.

## Time

- Generation and fix rounds in the factory: 2916 s of model time
- Hand fix: 120 min

## Tokens

- Calls: 8
- input_tokens: 1755791
- output_tokens: 140858
- Cost: USD 3.5039

| Phase | Calls | Input | Output | USD |
|---|---|---|---|---|
| fix-1 | 2 | 499907 | 9077 | 0.5777 |
| fix-2 | 2 | 337346 | 26188 | 0.4786 |
| fix-3 | 1 | 359926 | 21587 | 0.4727 |
| fix-4 | 1 | 542434 | 12856 | 0.4872 |
| generation | 2 | 16178 | 71150 | 1.4877 |

## Errors, causes and fixes

- The factory ran out of its fix budget with the gates still failing.
- Hand fix cause: detekt violations (ThrowsCount, LongMethod, complexity), JVM getLines clash, R06 false positive on ticket tier, jqwik range scale
- Hand fix: added usageError helper, split YamlParser and BurnRateGenerator, narrowed R06 to long-window page tiers, fixed jqwik DoubleRange

## Decisions

- See docs/decisions/.

## Verification

- The factory gate image ran scripts/check.sh to exit 0 after the hand fix.
