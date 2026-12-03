package io.github.trysac.sre_runbooks_slo

/**
 * Thrown when a required text input is empty or contains only whitespace.
 */
public class BlankInputException :
    SloException("BLANK_INPUT", "input is blank")
