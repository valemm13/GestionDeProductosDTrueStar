package co.com.dtruestar.ecommerce.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.UUID;

import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;
import org.springframework.data.annotation.CreatedBy;
import org.springframework.data.annotation.LastModifiedBy;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import com.fasterxml.jackson.annotation.JsonBackReference;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.DecimalMin;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "product_variant")
@EntityListeners(AuditingEntityListener.class)
public class ProductVariant {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne
    @JoinColumn(name = "product_id", nullable = false)
    @JsonBackReference
    private Product product;

    @ManyToOne
    @JoinColumn(name = "gauge_id")
    private Gauge gauge;

    @ManyToOne
    @JoinColumn(name = "size_id")
    private Size size;

    @ManyToOne
    @JoinColumn(name = "brand_id")
    private Brand brand;

    @ManyToOne
    @JoinColumn(name = "color_id")
    private Color color;

    private byte[] image;

    @NotNull(message = "Price cannot be null")
    @Positive(message = "Price must be a positive number")
    private BigDecimal price;

    @NotNull(message = "Price cannot be null")
    @PositiveOrZero(message = "Stock must be zero or a positive number")
    private Integer stock;
    private Boolean status;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @CreatedBy
    @Column(nullable = false, updatable = false)
    private UUID createdBy;

    @LastModifiedBy
    @Column(insertable = false)
    private UUID lastModifiedBy;

    @DecimalMin(value = "0.00", inclusive = true, message = "El costo no puede ser negativo")
    @Column(precision = 19, scale = 2)
    private BigDecimal cost;

    @Column(nullable = true)
    private BigDecimal discountPercentage;

    @Column(nullable = true)
    private LocalDateTime discountStartDate;

    @Column(nullable = true)
    private LocalDateTime discountEndDate;

    @Transient
    public BigDecimal getMargin() {
        if (this.price == null || this.cost == null || this.price.compareTo(BigDecimal.ZERO) <= 0) {
            return BigDecimal.ZERO;
        }
        BigDecimal profit = this.price.subtract(this.cost);
        BigDecimal margin = profit.divide(this.price, 4, RoundingMode.HALF_UP);
        return margin.multiply(new BigDecimal("100")).setScale(2, RoundingMode.HALF_UP);
    }

    private String description;

    @Transient
    public BigDecimal getEffectivePrice() {
        if (discountPercentage != null && discountPercentage.compareTo(BigDecimal.ZERO) > 0 &&
                discountStartDate != null && !LocalDateTime.now().isBefore(discountStartDate) &&
                discountEndDate != null && !LocalDateTime.now().isAfter(discountEndDate)) {

            BigDecimal discountFactor = BigDecimal.ONE
                    .subtract(discountPercentage.divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP));
            return this.price.multiply(discountFactor).setScale(2, RoundingMode.HALF_UP);
        }
        return this.price;
    }
}