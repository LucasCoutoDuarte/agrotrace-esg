package br.com.agrotrace.compliance.rules;

public record RuleResult(EsgRule rule, boolean satisfied, String detail) {
}
