package com.devikapps.vaikaparts.service;

import com.devikapps.vaikaparts.endpoint.rest.controller.model.PublicDemandResponse;
import com.devikapps.vaikaparts.endpoint.rest.controller.model.PublicSellerResponse;
import com.devikapps.vaikaparts.exception.ResourceNotFoundException;
import com.devikapps.vaikaparts.mapper.exchange.DemandMapper;
import com.devikapps.vaikaparts.mapper.user.SellerMapper;
import com.devikapps.vaikaparts.model.classifier.UserStatus;
import com.devikapps.vaikaparts.model.classifier.UserType;
import com.devikapps.vaikaparts.model.exchange.Demand;
import com.devikapps.vaikaparts.model.user.Seller;
import com.devikapps.vaikaparts.repository.DemandRepository;
import com.devikapps.vaikaparts.repository.UserRepository;
import com.devikapps.vaikaparts.repository.model.user.JSeller;
import com.devikapps.vaikaparts.service.util.Paginator;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PublicDiscoveryService {
  private final UserRepository users;
  private final DemandRepository demands;
  private final SellerMapper sellers;
  private final DemandMapper demandMapper;
  private final Paginator paginator;

  public Page<PublicSellerResponse> sellers(Integer page, Integer size) {
    return users
        .findAllByUserTypeAndStatus(UserType.SELLER, UserStatus.ENABLED, pageable(page, size))
        .map(user -> publicSeller(sellers.toSeller((JSeller) user)));
  }

  public PublicSellerResponse seller(String id) {
    var user =
        users
            .findJUserById(id)
            .orElseThrow(() -> new ResourceNotFoundException("Seller not found"));
    if (!(user instanceof JSeller seller) || user.getStatus() != UserStatus.ENABLED) {
      throw new ResourceNotFoundException("Seller not found");
    }
    return publicSeller(sellers.toSeller(seller));
  }

  public Page<PublicDemandResponse> demands(Integer page, Integer size) {
    return demands
        .findAllPublishedWithRelations(pageable(page, size))
        .map(demandMapper::toDomain)
        .map(this::publicDemand);
  }

  private Pageable pageable(Integer page, Integer size) {
    var values = paginator.apply(page, size);
    return PageRequest.of(
        values.get("page"),
        values.get("size"),
        Sort.by(Sort.Direction.DESC, "createdAt").and(Sort.by(Sort.Direction.DESC, "id")));
  }

  private PublicSellerResponse publicSeller(Seller seller) {
    var location = seller.getLocation();
    return new PublicSellerResponse(
        seller.getId(),
        seller.getGarageName(),
        seller.getProfileImgUrl(),
        location == null ? null : location.city(),
        location == null ? null : location.region(),
        seller.getArrondissement(),
        seller.getCategoryList(),
        seller.getHandleAllCategory(),
        seller.getIsDeliverying(),
        seller.getIsVerified());
  }

  private PublicDemandResponse publicDemand(Demand demand) {
    var part = demand.getPart();
    var publicPart =
        part == null
            ? null
            : new PublicDemandResponse.PublicPart(
                part.getName(),
                part.getCarBrand(),
                part.getCarModel(),
                part.getCarYear() == null ? null : part.getCarYear().getValue(),
                part.getPartCategory(),
                part.getImageUrls());
    return new PublicDemandResponse(
        demand.getId(),
        demand.getDescription(),
        demand.getCreatedAt(),
        publicPart,
        demand.getAttachedPhotosUrls());
  }
}
