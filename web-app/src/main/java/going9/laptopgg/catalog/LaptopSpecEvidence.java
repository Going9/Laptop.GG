package going9.laptopgg.catalog;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.Instant;

@Entity
@Table(name = "laptop_spec_evidence", uniqueConstraints = {
        @UniqueConstraint(name = "uq_laptop_spec_evidence_laptop_field",
                columnNames = {"laptop_id", "field"})
})
public class LaptopSpecEvidence {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "laptop_id", nullable = false)
    private Long laptopId;

    @Column(name = "field", nullable = false, length = 40)
    private String field;

    @Column(name = "\"value\"", length = 255)
    private String value;

    @Column(name = "source_type", nullable = false, length = 16)
    private String sourceType;

    @Column(name = "source_url", nullable = false, length = 2048)
    private String sourceUrl;

    @Column(name = "verified_at", nullable = false)
    private Instant verifiedAt;

    public LaptopSpecEvidence() {
    }

    public LaptopSpecEvidence(Long laptopId, String field, String value, String sourceType,
                              String sourceUrl, Instant verifiedAt) {
        this.laptopId = laptopId;
        this.field = field;
        this.value = value;
        this.sourceType = sourceType;
        this.sourceUrl = sourceUrl;
        this.verifiedAt = verifiedAt;
    }

    public Long getId() {
        return id;
    }

    public Long getLaptopId() {
        return laptopId;
    }

    public String getField() {
        return field;
    }

    public void setField(String field) {
        this.field = field;
    }

    public String getValue() {
        return value;
    }

    public void setValue(String value) {
        this.value = value;
    }

    public String getSourceType() {
        return sourceType;
    }

    public void setSourceType(String sourceType) {
        this.sourceType = sourceType;
    }

    public String getSourceUrl() {
        return sourceUrl;
    }

    public void setSourceUrl(String sourceUrl) {
        this.sourceUrl = sourceUrl;
    }

    public Instant getVerifiedAt() {
        return verifiedAt;
    }

    public void setVerifiedAt(Instant verifiedAt) {
        this.verifiedAt = verifiedAt;
    }
}
