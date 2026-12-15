package com.einsteinmods.festiveseasons.client.model;

import com.einsteinmods.festiveseasons.client.FestiveLook;

/** Which setting turns a swapped vanilla model (block or item) into its Christmas version. */
enum FestiveSwap {
  CHRISTMAS_FOOD {
    @Override
    boolean shows(FestiveLook look) {
      return look.christmasFood();
    }
  },
  POINSETTIA {
    @Override
    boolean shows(FestiveLook look) {
      return look.poinsettias();
    }
  };

  abstract boolean shows(FestiveLook look);
}
