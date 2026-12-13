package com.devikapps.vaikaparts.repository;

import static java.util.stream.Collectors.toMap;

import com.devikapps.vaikaparts.repository.model.exchange.JCatalogFraudReport;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CatalogFraudReportRepository extends JpaRepository<JCatalogFraudReport, String> {
  List<JCatalogFraudReport> findByItemIdOrderByCreatedAtDesc(String itemId);

  interface ItemCount {
    String getItemId();

    long getTotal();
  }

  @Query(
      """
      select r.item.id as itemId, count(r) as total from JCatalogFraudReport r
      where r.item.id in :itemIds group by r.item.id
      """)
  List<ItemCount> groupedCounts(@Param("itemIds") Collection<String> itemIds);

  default Map<String, Long> countByItemIds(Collection<String> itemIds) {
    if (itemIds.isEmpty()) return Map.of();
    return groupedCounts(itemIds).stream()
        .collect(toMap(ItemCount::getItemId, ItemCount::getTotal));
  }
}
