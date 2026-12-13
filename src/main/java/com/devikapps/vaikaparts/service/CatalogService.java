package com.devikapps.vaikaparts.service;

import com.devikapps.vaikaparts.endpoint.rest.controller.model.exchange.CatalogRequest;
import com.devikapps.vaikaparts.endpoint.rest.controller.model.exchange.CatalogResponse;
import com.devikapps.vaikaparts.exception.ResourceNotFoundException;
import com.devikapps.vaikaparts.file.BucketComponent;
import com.devikapps.vaikaparts.model.classifier.*;
import com.devikapps.vaikaparts.repository.CatalogRepository;
import com.devikapps.vaikaparts.repository.model.exchange.JCatalogItem;
import com.devikapps.vaikaparts.service.util.ImageUploader;
import com.devikapps.vaikaparts.service.util.Paginator;
import jakarta.persistence.criteria.Predicate;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class CatalogService {
  private final CatalogRepository repository;
  private final UserService users;
  private final ImageUploader uploader;
  private final BucketComponent bucket;
  private final Paginator paginator;

  @Transactional(readOnly = true)
  public Page<CatalogResponse> publicList(
      Integer page,
      Integer size,
      PartCategory category,
      String brand,
      String model,
      PartCondition condition,
      BigDecimal minPrice,
      BigDecimal maxPrice,
      String search) {
    if ((minPrice != null && minPrice.signum() < 0)
        || (maxPrice != null && maxPrice.signum() < 0)
        || (minPrice != null && maxPrice != null && minPrice.compareTo(maxPrice) > 0))
      throw new IllegalArgumentException("Invalid price range");
    Specification<JCatalogItem> specification =
        (root, query, cb) -> {
          List<Predicate> filters = new ArrayList<>();
          filters.add(cb.equal(root.get("status"), PostStatus.PUBLISHED));
          filters.add(cb.equal(root.get("seller").get("status"), UserStatus.ENABLED));
          if (category != null) filters.add(cb.equal(root.get("partCategory"), category));
          if (condition != null) filters.add(cb.equal(root.get("condition"), condition));
          if (brand != null && !brand.isBlank())
            filters.add(
                cb.equal(
                    cb.lower(root.get("carBrand")),
                    brand.trim().toLowerCase(java.util.Locale.ROOT)));
          if (model != null && !model.isBlank())
            filters.add(
                cb.equal(
                    cb.lower(root.get("carModel")),
                    model.trim().toLowerCase(java.util.Locale.ROOT)));
          if (minPrice != null) filters.add(cb.greaterThanOrEqualTo(root.get("price"), minPrice));
          if (maxPrice != null) filters.add(cb.lessThanOrEqualTo(root.get("price"), maxPrice));
          if (search != null && !search.isBlank())
            filters.add(
                cb.like(
                    cb.lower(root.get("name")),
                    "%"
                        + search
                            .trim()
                            .toLowerCase(java.util.Locale.ROOT)
                            .replace("%", "\\%")
                            .replace("_", "\\_")
                        + "%",
                    '\\'));
          return cb.and(filters.toArray(Predicate[]::new));
        };
    return repository.findAll(specification, pagination(page, size)).map(this::toResponse);
  }

  @Transactional(readOnly = true)
  public CatalogResponse publicDetail(String id) {
    var item = find(id);
    if (item.getStatus() != PostStatus.PUBLISHED
        || item.getSeller().getStatus() != UserStatus.ENABLED)
      throw new ResourceNotFoundException("Catalog item not found");
    return toResponse(item);
  }

  @Transactional(readOnly = true)
  public Page<CatalogResponse> mine(Integer page, Integer size) {
    var seller = users.getCurrentSeller();
    Specification<JCatalogItem> own =
        (root, query, cb) -> cb.equal(root.get("seller").get("id"), seller.getId());
    return repository.findAll(own, pagination(page, size)).map(this::toResponse);
  }

  @Transactional
  public CatalogResponse create(CatalogRequest request, boolean published) {
    var seller = users.getCurrentSeller();
    var now = OffsetDateTime.now();
    var item = new JCatalogItem();
    item.setId(UUID.randomUUID().toString());
    item.setSeller(seller);
    applyRequest(item, request);
    item.setStatus(published ? PostStatus.PUBLISHED : PostStatus.DRAFT);
    item.setCreatedAt(now);
    item.setUpdatedAt(now);
    return toResponse(repository.saveAndFlush(item));
  }

  @Transactional
  public CatalogResponse update(String id, CatalogRequest request) {
    var seller = users.getCurrentSeller();
    var item = find(id);
    if (!item.getSeller().getId().equals(seller.getId()))
      throw new ResourceNotFoundException("Catalog item not found");
    applyRequest(item, request);
    item.setUpdatedAt(OffsetDateTime.now());
    return toResponse(repository.saveAndFlush(item));
  }

  private void applyRequest(JCatalogItem item, CatalogRequest request) {
    applyFields(item, request);
    item.getImageKeys().addAll(uploader.apply(request.images(), "catalog/"));
  }

  static void applyFields(JCatalogItem item, CatalogRequest request) {
    item.setName(request.name().trim());
    item.setCarBrand(request.carBrand().trim());
    item.setCarModel(request.carModel().trim());
    item.setCarYear(request.carYear());
    item.setPartCategory(request.partCategory());
    item.setCondition(request.condition());
    item.setPrice(request.price());
    item.setDescription(request.description().trim());
  }

  @Transactional
  public CatalogResponse status(String id, PostStatus status) {
    var seller = users.getCurrentSeller();
    var item = find(id);
    if (!item.getSeller().getId().equals(seller.getId()))
      throw new ResourceNotFoundException("Catalog item not found");
    if (item.isManagerSuspended()) throw new IllegalStateException("Item suspended by a manager");
    if (status != PostStatus.PUBLISHED
        && status != PostStatus.SUSPENDED
        && status != PostStatus.SATISFIED)
      throw new IllegalArgumentException("Unsupported catalog status");
    item.setStatus(status);
    item.setUpdatedAt(OffsetDateTime.now());
    return toResponse(repository.save(item));
  }

  private JCatalogItem find(String id) {
    return repository
        .findById(id)
        .orElseThrow(() -> new ResourceNotFoundException("Catalog item not found"));
  }

  Pageable pagination(Integer page, Integer size) {
    var values = paginator.apply(page, size);
    return PageRequest.of(
        values.get("page"),
        values.get("size"),
        Sort.by(Sort.Direction.DESC, "createdAt").and(Sort.by("id")));
  }

  CatalogResponse toResponse(JCatalogItem item) {
    var seller = item.getSeller();
    return new CatalogResponse(
        item.getId(),
        item.getName(),
        item.getCarBrand(),
        item.getCarModel(),
        item.getCarYear(),
        item.getPartCategory(),
        item.getCondition(),
        item.getPrice(),
        item.getDescription(),
        item.getImageKeys().stream().map(key -> bucket.presign(key, Duration.ofDays(7))).toList(),
        item.getStatus(),
        seller.getId(),
        seller.getGarageName(),
        Boolean.TRUE.equals(seller.getIsVerified()),
        item.getCreatedAt(),
        item.getUpdatedAt());
  }
}
