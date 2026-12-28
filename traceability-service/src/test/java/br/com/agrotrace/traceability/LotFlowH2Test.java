package br.com.agrotrace.traceability;

/** O H2 não tem a trigger de imutabilidade, então a adulteração é feita diretamente. */
class LotFlowH2Test extends LotFlowScenarios {

    @Override
    void tamper(String sql, Object... args) {
        jdbc.update(sql, args);
    }
}
