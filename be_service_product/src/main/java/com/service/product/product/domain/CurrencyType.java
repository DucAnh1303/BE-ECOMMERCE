package com.service.product.product.domain;

public enum CurrencyType {
    VND,
    CNY,
    USD;


    public String getValue(CurrencyType currencyType) {
        return switch (currencyType) {
            case VND, CNY, USD -> this.name();
        };
    }


}
