package com.lingxiao.modules.ec.dto;

import lombok.Data;

import java.math.BigDecimal;

/** 销售信息里的同行价格行：价格、销量、采集日期。 */
@Data
public class CompetitorPriceRow {

    private BigDecimal price;

    private Integer sales;

    /** yyyy-MM-dd */
    private String recordDate;

    private String remark;
}
