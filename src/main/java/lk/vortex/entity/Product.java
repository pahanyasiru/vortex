package lk.vortex.entity;

import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;

import java.io.Serializable;
import java.math.BigDecimal;
import java.sql.Types;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.Set;

@Entity
@Table(name = "product")
public class Product implements Serializable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private int id;

    @Column(length = 45, nullable = false)
    private String name;

    @Column(columnDefinition = "TEXT", nullable = false)
    private String description;

    @Column(precision = 10, scale = 2, nullable = false)
    private BigDecimal price;

    @ManyToOne
    @JoinColumn(name = "gender_id", nullable = false)
    private Gender gender;

    @ManyToOne
    @JoinColumn(name = "category_id", nullable = false)
    private Category category;

    @JdbcTypeCode(Types.TINYINT)
    @Column(name = "is_koko_available", nullable = false)
    private boolean isKokoAvailable;

    @JdbcTypeCode(Types.TINYINT)
    @Column(name = "is_mint_available", nullable = false)
    private boolean isMintAvailable;

    @JdbcTypeCode(Types.TINYINT)
    @Column(name = "is_returnable")
    private Boolean isReturnable;

    @Column(name = "added_at", nullable = false)
    private LocalDateTime addedAt;

    @Column(name = "deleted_at")
    private LocalDateTime deletedAt;

    @ManyToMany
    @JoinTable(
        name = "product_has_size",
        joinColumns = @JoinColumn(name = "product_id"),
        inverseJoinColumns = @JoinColumn(name = "size_id")
    )
    private Set<Size> sizes = new HashSet<>();

    @ManyToMany
    @JoinTable(
        name = "product_has_color",
        joinColumns = @JoinColumn(name = "product_id"),
        inverseJoinColumns = @JoinColumn(name = "color_id")
    )
    private Set<Color> colors = new HashSet<>();

    @ManyToMany
    @JoinTable(
        name = "keywords_has_product",
        joinColumns = @JoinColumn(name = "product_id"),
        inverseJoinColumns = @JoinColumn(name = "keywords_id")
    )
    private Set<Keywords> keywords = new HashSet<>();

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public BigDecimal getPrice() {
        return price;
    }

    public void setPrice(BigDecimal price) {
        this.price = price;
    }

    public Gender getGender() {
        return gender;
    }

    public void setGender(Gender gender) {
        this.gender = gender;
    }

    public Category getCategory() {
        return category;
    }

    public void setCategory(Category category) {
        this.category = category;
    }

    public boolean isKokoAvailable() {
        return isKokoAvailable;
    }

    public boolean getIsKokoAvailable() {
        return isKokoAvailable;
    }

    public void setKokoAvailable(boolean isKokoAvailable) {
        this.isKokoAvailable = isKokoAvailable;
    }

    public void setIsKokoAvailable(boolean isKokoAvailable) {
        this.isKokoAvailable = isKokoAvailable;
    }

    public boolean isMintAvailable() {
        return isMintAvailable;
    }

    public boolean getIsMintAvailable() {
        return isMintAvailable;
    }

    public void setMintAvailable(boolean isMintAvailable) {
        this.isMintAvailable = isMintAvailable;
    }

    public void setIsMintAvailable(boolean isMintAvailable) {
        this.isMintAvailable = isMintAvailable;
    }

    public Boolean isReturnable() {
        return isReturnable;
    }

    public Boolean getIsReturnable() {
        return isReturnable;
    }

    public void setReturnable(Boolean isReturnable) {
        this.isReturnable = isReturnable;
    }

    public void setIsReturnable(Boolean isReturnable) {
        this.isReturnable = isReturnable;
    }

    public LocalDateTime getAddedAt() {
        return addedAt;
    }

    public void setAddedAt(LocalDateTime addedAt) {
        this.addedAt = addedAt;
    }

    public LocalDateTime getDeletedAt() {
        return deletedAt;
    }

    public void setDeletedAt(LocalDateTime deletedAt) {
        this.deletedAt = deletedAt;
    }

    public Set<Size> getSizes() {
        return sizes;
    }

    public void setSizes(Set<Size> sizes) {
        this.sizes = sizes;
    }

    public Set<Color> getColors() {
        return colors;
    }

    public void setColors(Set<Color> colors) {
        this.colors = colors;
    }

    public Set<Keywords> getKeywords() {
        return keywords;
    }

    public void setKeywords(Set<Keywords> keywords) {
        this.keywords = keywords;
    }
}
