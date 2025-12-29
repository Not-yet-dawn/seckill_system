package com.wsj.seckill.common.util;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.math.RoundingMode;

/**
 * 金额工具类：提供分与元之间的转换方法 (BigInteger add/multiply, 用于 BIGINT 金额计算)
 */
public class MoneyUtil {
    
    /**
     * 分转元
     * @param fen 分 (BIGINT)
     * @return 元 (BigDecimal)
     */
    public static BigDecimal fenToYuan(BigInteger fen) {
        if (fen == null) {
            return BigDecimal.ZERO;
        }
        return new BigDecimal(fen).divide(new BigDecimal(100), 2, RoundingMode.HALF_UP);
    }
    
    /**
     * 元转分
     * @param yuan 元 (BigDecimal)
     * @return 分 (BIGINT)
     */
    public static BigInteger yuanToFen(BigDecimal yuan) {
        if (yuan == null) {
            return BigInteger.ZERO;
        }
        return yuan.multiply(new BigDecimal(100)).toBigInteger();
    }
    
    /**
     * 分转元字符串
     * @param fen 分 (BIGINT)
     * @return 元字符串
     */
    public static String fenToYuanString(BigInteger fen) {
        return fenToYuan(fen).toString();
    }
    
    /**
     * 元字符串转分
     * @param yuanStr 元字符串
     * @return 分 (BIGINT)
     */
    public static BigInteger yuanStringToFen(String yuanStr) {
        if (yuanStr == null || yuanStr.isEmpty()) {
            return BigInteger.ZERO;
        }
        return yuanToFen(new BigDecimal(yuanStr));
    }
    
    /**
     * 金额相加 (分)
     * @param fen1 分1
     * @param fen2 分2
     * @return 相加结果
     */
    public static BigInteger addFen(BigInteger fen1, BigInteger fen2) {
        if (fen1 == null) fen1 = BigInteger.ZERO;
        if (fen2 == null) fen2 = BigInteger.ZERO;
        return fen1.add(fen2);
    }
    
    /**
     * 金额相减 (分)
     * @param fen1 分1
     * @param fen2 分2
     * @return 相减结果
     */
    public static BigInteger subtractFen(BigInteger fen1, BigInteger fen2) {
        if (fen1 == null) fen1 = BigInteger.ZERO;
        if (fen2 == null) fen2 = BigInteger.ZERO;
        return fen1.subtract(fen2);
    }
    
    /**
     * 金额相乘 (分)
     * @param fen 分
     * @param multiplier 乘数
     * @return 相乘结果
     */
    public static BigInteger multiplyFen(BigInteger fen, int multiplier) {
        if (fen == null) fen = BigInteger.ZERO;
        return fen.multiply(BigInteger.valueOf(multiplier));
    }
}