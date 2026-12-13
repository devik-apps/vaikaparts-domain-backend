package com.devikapps.vaikaparts.repository.model.exchange;

import com.devikapps.vaikaparts.model.classifier.PartCategory;
import com.devikapps.vaikaparts.model.classifier.PartCondition;
import com.devikapps.vaikaparts.model.classifier.PostStatus;
import com.devikapps.vaikaparts.repository.model.user.JSeller;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "catalog_items")
@Getter
@Setter
public class JCatalogItem {
  @Id private String id;
  @Version private long version;
  private boolean managerSuspended;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "seller_id", nullable = false)
  private JSeller seller;

  private String name;
  private String carBrand;
  private String carModel;
  private int carYear;

  @Enumerated(EnumType.STRING)
  private PartCategory partCategory;

  @Enumerated(EnumType.STRING)
  private PartCondition condition;

  private BigDecimal price;
  private String description;

  @Enumerated(EnumType.STRING)
  private PostStatus status;

  private OffsetDateTime createdAt;
  private OffsetDateTime updatedAt;

  @ElementCollection
  @CollectionTable(name = "catalog_item_photos", joinColumns = @JoinColumn(name = "item_id"))
  @Column(name = "image_key")
  private List<String> imageKeys = new ArrayList<>();
}
