package fit.hutech.giuaky_buithanhthien_3028.entities;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.Hibernate;

import java.util.Objects;

@Getter
@Setter
@ToString
@RequiredArgsConstructor
@AllArgsConstructor
@Builder
@Entity
@Table(name = "address")
public class Address {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    @ToString.Exclude
    private User user;

    @Column(name = "receiver_name", nullable = false, length = 120)
    private String receiverName;

    @Column(name = "phone", nullable = false, length = 20)
    private String phone;

    @Column(name = "line1", nullable = false, length = 255)
    private String line1;

    @Column(name = "ward", length = 120)
    private String ward;

    @Column(name = "ward_code", length = 32)
    private String wardCode;

    @Column(name = "district_id")
    private Integer districtId;

    @Column(name = "district", nullable = false, length = 120)
    private String district;

    @Column(name = "province_id")
    private Integer provinceId;

    @Column(name = "city", nullable = false, length = 120)
    private String city;

    @Column(name = "is_default", nullable = false)
    @Builder.Default
    private Boolean isDefault = false;

    public String toCompactAddress() {
        String wardPart = ward == null || ward.isBlank() ? "" : ward.trim() + ", ";
        return line1 + ", " + wardPart + district + ", " + city;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (o == null || Hibernate.getClass(this) != Hibernate.getClass(o)) {
            return false;
        }
        Address address = (Address) o;
        return id != null && Objects.equals(id, address.id);
    }

    @Override
    public int hashCode() {
        return getClass().hashCode();
    }
}
