package com.devikapps.vaikaparts.model.classifier;

public enum ContactUnlockCategory {
  MANUAL,
  PAID,
  FREE;

  public static final String MANUAL_PROVIDER = "MANUAL_ORANGE_MONEY";
  public static final String FREE_PROVIDER = "FREE";

  public static ContactUnlockCategory fromProvider(String provider) {
    if (MANUAL_PROVIDER.equals(provider)) return MANUAL;
    if (FREE_PROVIDER.equals(provider)) return FREE;
    return PAID;
  }
}
