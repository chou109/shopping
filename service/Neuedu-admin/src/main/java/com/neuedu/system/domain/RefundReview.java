package com.neuedu.system.domain;

import lombok.Data;

@Data
public class RefundReview {
    private Integer status;
    private String opinion;
    private boolean returned;
    private String returnCarrier;
    private String returnTrackingNo;
}
