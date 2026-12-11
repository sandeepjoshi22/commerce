package com.sandeep.commerce.order.domain;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

/** Maps the sealed {@link OrderStatus} to its TEXT code and back. */
@Converter(autoApply = true)
class OrderStatusConverter implements AttributeConverter<OrderStatus, String> {

    @Override
    public String convertToDatabaseColumn(OrderStatus status) {
        return status == null ? null : status.code();
    }

    @Override
    public OrderStatus convertToEntityAttribute(String code) {
        return code == null ? null : OrderStatus.fromCode(code);
    }
}
