package com.gbkarena.dto;

import com.gbkarena.model.StadiumSection;

public record SectionDto(String code, String name, String color, long price, String priceLabel, int capacity,
                         long available, String positionInfo, boolean premium, int blockCount, String gateInfo) {

    public static SectionDto of(StadiumSection s, long available, String priceLabel) {
        return new SectionDto(s.getCode(), s.getName(), s.getColor(), s.getPrice(), priceLabel, s.getCapacity(),
                available, s.getPositionInfo(), s.isPremium(), s.getBlockCount(), s.getGateInfo());
    }
}
