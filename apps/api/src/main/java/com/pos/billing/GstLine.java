package com.pos.billing;

public record GstLine(long inclusiveUnitPricePaise, int quantity, int gstRate) {
}
