package fit.hutech.giuaky_buithanhthien_3028.entities;

import fit.hutech.giuaky_buithanhthien_3028.enums.OrderStatus;
import jakarta.persistence.*;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.*;
import org.hibernate.Hibernate;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

@Getter
@Setter
@ToString
@RequiredArgsConstructor
@AllArgsConstructor
@Builder
@Entity
@Table(name = "invoices")
public class Invoice {
    @Id
    @Column(name = "id", length = 36)
    private String id;
    
    @PrePersist
    public void prePersist() {
        if (id == null) {
            id = UUID.randomUUID().toString();
        }
    }
    
    @Column(name = "invoice_date")
    @Builder.Default
    private Date invoiceDate = new Date();
    
    @Column(name = "total")
    @PositiveOrZero(message = "Total must be zero or positive")
    private Double price;

    @Column(name = "subtotal")
    private Double subtotal;

    @Column(name = "shipping_fee")
    @Builder.Default
    private Double shippingFee = 0D;

    @Column(name = "discount_amount")
    @Builder.Default
    private Double discountAmount = 0D;

    @Column(name = "final_total")
    private Double finalTotal;

    @Column(name = "voucher_code", length = 50)
    private String voucherCode;

    @Column(name = "receiver_name", length = 120)
    private String receiverName;

    @Column(name = "receiver_phone", length = 20)
    private String receiverPhone;

    @Column(name = "receiver_address", length = 500)
    private String receiverAddress;
    
    @Column(name = "payment_status")
    @Builder.Default
    private String paymentStatus = "PENDING";
    
    @Column(name = "payment_method")
    private String paymentMethod;

    @Enumerated(EnumType.STRING)
    @Column(name = "order_status", length = 20)
    @Builder.Default
    private OrderStatus orderStatus = OrderStatus.PENDING;
    
    @OneToMany(mappedBy = "invoice", cascade = CascadeType.ALL)
    @ToString.Exclude
    @Builder.Default
    private List<ItemInvoice> itemInvoices = new ArrayList<>();

    @OneToMany(mappedBy = "invoice", cascade = CascadeType.ALL, orphanRemoval = true)
    @ToString.Exclude
    @Builder.Default
    private List<InvoiceStatusHistory> statusHistories = new ArrayList<>();

    @Override
    public boolean equals(Object o) {
        if (this == o)
            return true;
        if (o == null || Hibernate.getClass(this) != Hibernate.getClass(o))
            return false;
        Invoice invoice = (Invoice) o;
        return getId() != null && Objects.equals(getId(),
                invoice.getId());
    }

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", referencedColumnName = "id")
    @ToString.Exclude
    private User user;

    @Override
    public int hashCode() {
        return getClass().hashCode();
    }
}
