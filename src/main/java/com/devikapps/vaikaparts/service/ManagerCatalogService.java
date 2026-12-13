package com.devikapps.vaikaparts.service;

import com.devikapps.vaikaparts.endpoint.rest.controller.model.exchange.CatalogRequest;
import com.devikapps.vaikaparts.endpoint.rest.controller.model.exchange.CatalogResponse;
import com.devikapps.vaikaparts.exception.ResourceNotFoundException;
import com.devikapps.vaikaparts.model.classifier.*;
import com.devikapps.vaikaparts.repository.CatalogFraudReportRepository;
import com.devikapps.vaikaparts.repository.CatalogRepository;
import com.devikapps.vaikaparts.repository.model.exchange.JCatalogFraudReport;
import com.devikapps.vaikaparts.repository.model.exchange.JCatalogItem;
import com.fasterxml.jackson.annotation.JsonUnwrapped;
import jakarta.persistence.criteria.Predicate;
import jakarta.validation.Validator;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ManagerCatalogService {
  private final UserService users;
  private final CatalogService catalog;
  private final CatalogRepository items;
  private final CatalogFraudReportRepository reports;
  private final Validator validator;

  public record Item(@JsonUnwrapped CatalogResponse item, long fraudReportCount) {}

  public record Update(
      String name,
      String carBrand,
      String carModel,
      Integer carYear,
      PartCategory partCategory,
      PartCondition condition,
      BigDecimal price,
      String description,
      PostStatus status) {}

  @Transactional(readOnly = true)
  public Page<Item> list(
      Integer page,
      Integer size,
      String q,
      PostStatus status,
      PartCondition condition,
      Boolean reported) {
    users.getCurrentManager();
    Specification<JCatalogItem> spec =
        (root, query, cb) -> {
          var filters = new ArrayList<Predicate>();
          if (status != null) filters.add(cb.equal(root.get("status"), status));
          if (condition != null) filters.add(cb.equal(root.get("condition"), condition));
          if (q != null && !q.isBlank()) {
            var pattern =
                "%"
                    + q.trim()
                        .toLowerCase(Locale.ROOT)
                        .replace("!", "!!")
                        .replace("%", "!%")
                        .replace("_", "!_")
                    + "%";
            filters.add(
                cb.or(
                    cb.like(cb.lower(root.get("name")), pattern, '!'),
                    cb.like(cb.lower(root.get("carBrand")), pattern, '!'),
                    cb.like(cb.lower(root.get("carModel")), pattern, '!'),
                    cb.like(cb.lower(root.get("seller").get("garageName")), pattern, '!')));
          }
          if (reported != null) {
            var sub = query.subquery(Integer.class);
            var report = sub.from(JCatalogFraudReport.class);
            sub.select(cb.literal(1)).where(cb.equal(report.get("item"), root));
            filters.add(reported ? cb.exists(sub) : cb.not(cb.exists(sub)));
          }
          return cb.and(filters.toArray(Predicate[]::new));
        };
    var result = items.findAll(spec, catalog.pagination(page, size));
    if (result.isEmpty())
      return new org.springframework.data.domain.PageImpl<>(
          List.of(), result.getPageable(), result.getTotalElements());
    var counts = reports.countByItemIds(result.stream().map(JCatalogItem::getId).toList());
    return result.map(
        item -> new Item(catalog.toResponse(item), counts.getOrDefault(item.getId(), 0L)));
  }

  @Transactional
  public Item update(String id, Update update) {
    users.getCurrentManager();
    var item =
        items
            .findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("Catalog item not found"));
    var status = update.status();
    if (status != null
        && !EnumSet.of(
                PostStatus.DRAFT, PostStatus.PUBLISHED, PostStatus.SUSPENDED, PostStatus.SATISFIED)
            .contains(status)) throw new IllegalArgumentException("Invalid catalog status");
    if (status == null
        || update.name() != null
        || update.carBrand() != null
        || update.carModel() != null
        || update.carYear() != null
        || update.partCategory() != null
        || update.condition() != null
        || update.price() != null
        || update.description() != null) {
      var fields =
          new CatalogRequest(
              update.name(),
              update.carBrand(),
              update.carModel(),
              update.carYear(),
              update.partCategory(),
              update.condition(),
              update.price(),
              update.description(),
              List.of());
      if (!validator.validate(fields).isEmpty())
        throw new IllegalArgumentException("Invalid catalog fields");
      CatalogService.applyFields(item, fields);
    }
    if (status != null) {
      item.setStatus(status);
      item.setManagerSuspended(status == PostStatus.SUSPENDED);
    }
    item.setUpdatedAt(OffsetDateTime.now());
    items.saveAndFlush(item);
    return new Item(
        catalog.toResponse(item), reports.countByItemIds(List.of(id)).getOrDefault(id, 0L));
  }
}
