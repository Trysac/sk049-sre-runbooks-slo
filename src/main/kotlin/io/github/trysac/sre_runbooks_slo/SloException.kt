package io.github.trysac.sre_runbooks_slo

/**
 * Base exception for the `sre-runbooks-slo` library and CLI.
 *
 * @property code Stable machine-readable error code.
 */
public open class SloException(
    public val code: String,
    message: String,
) : IllegalArgumentException(sanitizeMessage(message)) {
    public companion object {
        private const val MAX_MESSAGE_LEN: Int = 200

        private fun sanitizeMessage(msg: String): String =
            if (msg.length <= MAX_MESSAGE_LEN) msg else msg.substring(0, MAX_MESSAGE_LEN)
    }
}

/**
 * Exception thrown when CLI usage, file size, or YAML syntax is invalid (exit code 2).
 */
public class UsageException(
    code: String,
    message: String,
) : SloException(code, message)
