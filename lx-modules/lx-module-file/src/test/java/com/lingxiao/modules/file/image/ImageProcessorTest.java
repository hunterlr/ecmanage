package com.lingxiao.modules.file.image;

import com.lingxiao.modules.file.config.FileProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * ImageProcessor 裁剪测试：用内存里画出来的 PNG 验证，不依赖磁盘与外部库。
 */
@DisplayName("ImageProcessor 裁剪")
class ImageProcessorTest {

    private ImageProcessor processor;

    @BeforeEach
    void setUp() {
        processor = new ImageProcessor(new FileProperties());
    }

    private byte[] pngBytes(int width, int height) throws IOException {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        g.setColor(Color.WHITE);
        g.fillRect(0, 0, width, height);
        g.setColor(Color.RED);
        g.fillRect(0, 0, width / 2, height / 2);
        g.dispose();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(image, "png", out);
        return out.toByteArray();
    }

    @Test
    @DisplayName("按坐标裁剪后尺寸正确，像素来自裁剪区域")
    void cropRegion() throws IOException {
        byte[] source = pngBytes(200, 100);
        byte[] cropped = processor.crop(source, "png", 0, 0, 50, 40);

        assertThat(cropped).isNotNull();
        BufferedImage result = ImageIO.read(new ByteArrayInputStream(cropped));
        assertThat(result.getWidth()).isEqualTo(50);
        assertThat(result.getHeight()).isEqualTo(40);
        // 左上角区域原图为红色，裁出来也应是红色（RGB 红通道高、绿蓝低）
        int rgb = result.getRGB(10, 10);
        assertThat((rgb >> 16) & 0xFF).isGreaterThan(200);
        assertThat((rgb >> 8) & 0xFF).isLessThan(80);
    }

    @Test
    @DisplayName("裁剪区域超出原图时抛 IllegalArgumentException")
    void cropOutOfBounds() throws IOException {
        byte[] source = pngBytes(100, 100);

        assertThatThrownBy(() -> processor.crop(source, "png", 80, 80, 30, 30))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("超出图片范围");
    }

    @Test
    @DisplayName("不支持的格式返回 null，由调用方提示")
    void cropUnsupportedFormat() throws IOException {
        byte[] source = pngBytes(100, 100);
        assertThat(processor.crop(source, "webp", 0, 0, 10, 10)).isNull();
        assertThat(processor.crop(source, "txt", 0, 0, 10, 10)).isNull();
    }
}