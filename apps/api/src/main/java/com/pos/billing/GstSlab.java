package com.pos.billing;

public record GstSlab(int gstRate, long slabTotalPaise, long basePaise, long cgstPaise, long sgstPaise) {
}
