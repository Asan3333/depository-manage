package com.dreamchaser.depository_manage.utils;

import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Random;

/**
 * 图形验证码生成工具类
 * @author Dreamchaser
 */
public class CaptchaUtil {
    
    // 验证码字符集（去除容易混淆的字符）
    private static final String CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    
    // 验证码长度
    private static final int CODE_LENGTH = 4;
    
    // 图片宽度
    private static final int WIDTH = 120;
    
    // 图片高度
    private static final int HEIGHT = 40;
    
    // 干扰线数量
    private static final int LINE_COUNT = 20;
    
    // 噪点数量
    private static final int NOISE_COUNT = 50;
    
    private static final Random random = new Random();
    
    /**
     * 生成验证码结果对象
     */
    public static class CaptchaResult {
        private String code;
        private byte[] imageBytes;
        
        public CaptchaResult(String code, byte[] imageBytes) {
            this.code = code;
            this.imageBytes = imageBytes;
        }
        
        public String getCode() {
            return code;
        }
        
        public byte[] getImageBytes() {
            return imageBytes;
        }
    }
    
    /**
     * 生成验证码
     * @return 验证码结果对象，包含验证码字符串和图片字节数组
     */
    public static CaptchaResult generateCaptcha() {
        // 生成随机验证码字符串
        String code = generateRandomCode();
        
        // 创建图片
        BufferedImage image = new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_INT_RGB);
        Graphics2D g2d = image.createGraphics();
        
        // 设置抗锯齿
        g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        
        // 填充背景色
        g2d.setColor(getRandomColor(200, 250));
        g2d.fillRect(0, 0, WIDTH, HEIGHT);
        
        // 绘制干扰线
        drawInterferenceLines(g2d);
        
        // 绘制噪点
        drawNoise(g2d);
        
        // 绘制验证码字符
        drawCode(g2d, code);
        
        g2d.dispose();
        
        // 将图片转换为字节数组
        byte[] imageBytes = imageToBytes(image);
        
        return new CaptchaResult(code, imageBytes);
    }
    
    /**
     * 生成随机验证码字符串
     */
    private static String generateRandomCode() {
        StringBuilder code = new StringBuilder();
        for (int i = 0; i < CODE_LENGTH; i++) {
            code.append(CHARS.charAt(random.nextInt(CHARS.length())));
        }
        return code.toString();
    }
    
    /**
     * 获取随机颜色
     */
    private static Color getRandomColor(int min, int max) {
        if (min > 255) min = 255;
        if (max > 255) max = 255;
        if (min < 0) min = 0;
        if (max < 0) max = 0;
        if (min > max) {
            int temp = min;
            min = max;
            max = temp;
        }
        
        int r = random.nextInt(max - min) + min;
        int g = random.nextInt(max - min) + min;
        int b = random.nextInt(max - min) + min;
        
        return new Color(r, g, b);
    }
    
    /**
     * 绘制干扰线
     */
    private static void drawInterferenceLines(Graphics2D g2d) {
        for (int i = 0; i < LINE_COUNT; i++) {
            int x1 = random.nextInt(WIDTH);
            int y1 = random.nextInt(HEIGHT);
            int x2 = random.nextInt(WIDTH);
            int y2 = random.nextInt(HEIGHT);
            
            g2d.setColor(getRandomColor(50, 150));
            g2d.setStroke(new BasicStroke(1.0f));
            g2d.drawLine(x1, y1, x2, y2);
        }
    }
    
    /**
     * 绘制噪点
     */
    private static void drawNoise(Graphics2D g2d) {
        for (int i = 0; i < NOISE_COUNT; i++) {
            int x = random.nextInt(WIDTH);
            int y = random.nextInt(HEIGHT);
            
            g2d.setColor(getRandomColor(50, 150));
            g2d.fillOval(x, y, 2, 2);
        }
    }
    
    /**
     * 绘制验证码字符
     */
    private static void drawCode(Graphics2D g2d, String code) {
        // 字符间距
        int charWidth = WIDTH / CODE_LENGTH;
        
        for (int i = 0; i < code.length(); i++) {
            char c = code.charAt(i);
            
            // 随机字体大小
            int fontSize = 20 + random.nextInt(8);
            Font font = new Font("Arial", Font.BOLD, fontSize);
            g2d.setFont(font);
            
            // 随机颜色
            g2d.setColor(getRandomColor(20, 130));
            
            // 随机位置（在字符区域内）
            int x = i * charWidth + random.nextInt(charWidth / 3) + 10;
            int y = HEIGHT / 2 + random.nextInt(10) + 5;
            
            // 随机旋转角度
            double angle = (random.nextDouble() - 0.5) * 0.4;
            g2d.rotate(angle, x, y);
            
            // 绘制字符
            g2d.drawString(String.valueOf(c), x, y);
            
            // 恢复旋转
            g2d.rotate(-angle, x, y);
        }
    }
    
    /**
     * 将BufferedImage转换为字节数组
     */
    private static byte[] imageToBytes(BufferedImage image) {
        try (ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            ImageIO.write(image, "PNG", baos);
            return baos.toByteArray();
        } catch (IOException e) {
            throw new RuntimeException("生成验证码图片失败", e);
        }
    }
}
