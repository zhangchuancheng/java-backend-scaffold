package com.zcccode.initproject.utils;

import java.util.Random;

/**
 * 六位随机验证码生成工具。
 */
public final class RandomCodeUtil {

    private static final Random random = new Random();

    public static String getRandomCode() {
        int randomNum = random.nextInt(900000) + 100000; // 保证验证码是六位数
        return String.format("%06d", randomNum); // 整形化为字符串，不够六位左边补0
    }
}
