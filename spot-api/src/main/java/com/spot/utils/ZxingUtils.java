package com.spot.utils;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.MultiFormatWriter;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;
import lombok.extern.slf4j.Slf4j;
import org.springframework.util.Base64Utils;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.util.Hashtable;
import java.util.Map;

/**
 * 二维码生成工具类
 * 基于 Google ZXing 库
 */
@Slf4j
public class ZxingUtils {
    
    private static final int BLACK = 0xFF000000;
    private static final int WHITE = 0xFFFFFFFF;
    
    /**
     * 默认二维码尺寸
     */
    private static final int DEFAULT_QR_CODE_SIZE = 200;
    
    /**
     * 默认边框大小
     */
    private static final int DEFAULT_QUIET_ZONE = 1;

    /**
     * 将 BitMatrix 转换为 BufferedImage
     */
    private static BufferedImage toBufferedImage(BitMatrix matrix) {
        int width = matrix.getWidth();
        int height = matrix.getHeight();
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        for (int x = 0; x < width; x++) {
            for (int y = 0; y < height; y++) {
                image.setRGB(x, y, matrix.get(x, y) ? BLACK : WHITE);
            }
        }
        return image;
    }

    /**
     * 将 BitMatrix 写入文件
     */
    private static void writeToFile(BitMatrix matrix, String format, File file) throws IOException {
        BufferedImage image = toBufferedImage(matrix);
        if (!ImageIO.write(image, format, file)) {
            throw new IOException("Could not write an image of format " + format + " to " + file);
        }
    }

    /**
     * 将内容contents生成长宽均为width的图片，图片路径由imgPath指定
     *
     * @param contents 二维码内容
     * @param width 二维码宽度（像素）
     * @param imgPath 图片保存路径
     * @return 生成的图片文件
     */
    public static File getQRCodeImge(String contents, int width, String imgPath) {
        return getQRCodeImge(contents, width, width, imgPath);
    }

    /**
     * 将内容contents生成长为width，宽为height的图片，图片路径由imgPath指定
     *
     * @param contents 二维码内容
     * @param width 二维码宽度（像素）
     * @param height 二维码高度（像素）
     * @param imgPath 图片保存路径
     * @return 生成的图片文件
     */
    public static File getQRCodeImge(String contents, int width, int height, String imgPath) {
        try {
            Map<EncodeHintType, Object> hints = new Hashtable<>();
            hints.put(EncodeHintType.ERROR_CORRECTION, ErrorCorrectionLevel.M);
            hints.put(EncodeHintType.CHARACTER_SET, "UTF-8");

            BitMatrix bitMatrix = new MultiFormatWriter().encode(contents, BarcodeFormat.QR_CODE, width, height, hints);

            File imageFile = new File(imgPath);
            writeToFile(bitMatrix, "png", imageFile);

            return imageFile;

        } catch (Exception e) {
            log.error("生成二维码图片失败: contents={}, width={}, height={}, imgPath={}", contents, width, height, imgPath, e);
            return null;
        }
    }

    /**
     * 生成二维码，返回base64编码字符串
     *
     * @param contents 二维码内容
     * @param width 二维码宽度（像素）
     * @return Base64编码的二维码图片字符串
     */
    public static String getQRCodeImge(String contents, int width) {
        return getQRCodeImge(contents, width, DEFAULT_QUIET_ZONE);
    }

    /**
     * 生成二维码，返回base64编码字符串
     *
     * @param contents 二维码内容
     * @param width 二维码宽度（像素）
     * @param quietZone 边框大小
     * @return Base64编码的二维码图片字符串
     */
    public static String getQRCodeImge(String contents, int width, int quietZone) {
        try {
            Map<EncodeHintType, Object> hints = new Hashtable<>();
            hints.put(EncodeHintType.ERROR_CORRECTION, ErrorCorrectionLevel.M);
            hints.put(EncodeHintType.CHARACTER_SET, "UTF-8");
            hints.put(EncodeHintType.MARGIN, quietZone);

            BitMatrix bitMatrix = new MultiFormatWriter().encode(contents, BarcodeFormat.QR_CODE, width, width, hints);

            BufferedImage image = toBufferedImage(bitMatrix);
            ByteArrayOutputStream os = new ByteArrayOutputStream();
            ImageIO.write(image, "png", os);
            byte[] bytes = os.toByteArray();

            return Base64Utils.encodeToString(bytes);
        } catch (Exception e) {
            log.error("生成二维码Base64字符串失败: contents={}, width={}, quietZone={}", contents, width, quietZone, e);
            return null;
        }
    }
}
