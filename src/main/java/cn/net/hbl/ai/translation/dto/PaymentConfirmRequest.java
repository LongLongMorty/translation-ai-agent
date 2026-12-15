package cn.net.hbl.ai.translation.dto;

import lombok.Data;

/**
 * 确认支付请求（模拟三方回调）
 *
 * @author hbl
 * @version 1.0.0
 */
@Data
public class PaymentConfirmRequest {
    /**
     * 支付单号
     */
    private String paymentNo;
}