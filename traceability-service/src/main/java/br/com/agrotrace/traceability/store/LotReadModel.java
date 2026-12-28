package br.com.agrotrace.traceability.store;

import br.com.agrotrace.traceability.domain.LotStatus;
import br.com.agrotrace.traceability.domain.ProductionLot;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** Projeção de leitura do lote, gravada na mesma transação do evento que a originou. */
@Entity
@Table(name = "lot_read_model")
public class LotReadModel {

    @Id
    private UUID lotId;
    private String propertyName;
    private String carCode;
    private String crop;
    private String season;
    @Enumerated(EnumType.STRING)
    private LotStatus status;
    private BigDecimal harvestedKg;
    private String invoiceAccessKey;
    private long version;
    private String lastEventHash;
    private Instant updatedAt;

    protected LotReadModel() {
    }

    public LotReadModel(ProductionLot lot, Instant updatedAt) {
        this.lotId = lot.lotId();
        this.propertyName = lot.origin().propertyName();
        this.carCode = lot.origin().carCode();
        this.crop = lot.origin().crop();
        this.season = lot.origin().season();
        this.status = lot.status();
        this.harvestedKg = lot.harvestedKg();
        this.invoiceAccessKey = lot.invoiceAccessKey();
        this.version = lot.version();
        this.lastEventHash = lot.lastEventHash();
        this.updatedAt = updatedAt;
    }

    public UUID getLotId() {
        return lotId;
    }

    public String getPropertyName() {
        return propertyName;
    }

    public String getCarCode() {
        return carCode;
    }

    public String getCrop() {
        return crop;
    }

    public String getSeason() {
        return season;
    }

    public LotStatus getStatus() {
        return status;
    }

    public BigDecimal getHarvestedKg() {
        return harvestedKg;
    }

    public String getInvoiceAccessKey() {
        return invoiceAccessKey;
    }

    public long getVersion() {
        return version;
    }

    public String getLastEventHash() {
        return lastEventHash;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
