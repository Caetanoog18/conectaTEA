package com.github.caetanoog18.conectatea.student.application;

import com.github.caetanoog18.conectatea.student.application.exception.InvalidStudentPortraitException;
import com.github.caetanoog18.conectatea.student.application.exception.StudentPortraitTooLargeException;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

class StudentPortraitImageProcessorTest {
    private final StudentPortraitImageProcessor processor = new StudentPortraitImageProcessor();

    @Test
    void shouldNormalizePngImage() throws Exception {
        MockMultipartFile file = createImage(
                "png",
                500,
                300,
                Color.BLUE
        );

        byte[] result = processor.normalize(file);

        BufferedImage image = decode(result);

        assertThat(image.getWidth()).isEqualTo(256);
        assertThat(image.getHeight()).isEqualTo(256);
    }

    @Test
    void shouldNormalizeJpegImage() throws Exception {
        MockMultipartFile file = createImage(
                "jpg",
                300,
                500,
                Color.RED
        );

        byte[] result = processor.normalize(file);

        BufferedImage image = decode(result);

        assertThat(image.getWidth()).isEqualTo(256);
        assertThat(image.getHeight()).isEqualTo(256);
    }

    @Test
    void shouldAlwaysProduceJpegOutput() throws Exception {
        MockMultipartFile file = createImage(
                "png",
                400,
                400,
                Color.GREEN
        );

        byte[] result = processor.normalize(file);

        assertThat(result).isNotEmpty();

        assertThat(result[0]).isEqualTo((byte) 0xFF);
        assertThat(result[1]).isEqualTo((byte) 0xD8);
    }

    @Test
    void shouldRejectEmptyFile() {
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "empty.png",
                "image/png",
                new byte[0]
        );

        assertThrows(
                InvalidStudentPortraitException.class,
                () -> processor.normalize(file)
        );
    }

    @Test
    void shouldRejectNullFile() {
        assertThrows(
                InvalidStudentPortraitException.class,
                () -> processor.normalize(null)
        );
    }

    @Test
    void shouldRejectFakePngImage() {
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "fake.png",
                "image/png",
                new byte[]{1, 2, 3, 4}
        );

        assertThrows(
                InvalidStudentPortraitException.class,
                () -> processor.normalize(file)
        );
    }

    @Test
    void shouldRejectFileLargerThanTwoMiB() {
        byte[] content = new byte[2 * 1024 * 1024 + 1];

        MockMultipartFile file = new MockMultipartFile(
                "file",
                "large.png",
                "image/png",
                content
        );

        assertThrows(
                StudentPortraitTooLargeException.class,
                () -> processor.normalize(file)
        );
    }

    @Test
    void shouldRejectUnsupportedImageFormat() throws Exception {
        MockMultipartFile file = createImage(
                "gif",
                200,
                200,
                Color.BLUE
        );

        assertThrows(
                InvalidStudentPortraitException.class,
                () -> processor.normalize(file)
        );
    }

    @Test
    void shouldRejectExcessiveImageWidth() throws Exception {
        MockMultipartFile file = createImage(
                "png",
                6001,
                10,
                Color.BLUE
        );

        assertThrows(
                InvalidStudentPortraitException.class,
                () -> processor.normalize(file)
        );
    }

    @Test
    void shouldRejectExcessiveImageHeight() throws Exception {
        MockMultipartFile file = createImage(
                "png",
                10,
                6001,
                Color.BLUE
        );

        assertThrows(
                InvalidStudentPortraitException.class,
                () -> processor.normalize(file)
        );
    }

    @Test
    void shouldProcessImagesConcurrentlyWithoutMixingContents() throws Exception {
        MockMultipartFile redImage = createImage(
                "png",
                400,
                300,
                Color.RED
        );

        MockMultipartFile blueImage = createImage(
                "png",
                300,
                400,
                Color.BLUE
        );

        List<Future<byte[]>> results = new ArrayList<>();

        try (
                ExecutorService executor =
                        Executors.newFixedThreadPool(4)
        ) {
            for (int index = 0; index < 20; index++) {
                MockMultipartFile file = index % 2 == 0
                        ? redImage
                        : blueImage;

                results.add(
                        executor.submit(
                                () -> processor.normalize(file)
                        )
                );
            }

            for (int index = 0; index < results.size(); index++) {
                byte[] result = results.get(index)
                        .get(10, TimeUnit.SECONDS);

                BufferedImage image = decode(result);

                assertThat(image.getWidth()).isEqualTo(256);
                assertThat(image.getHeight()).isEqualTo(256);

                Color pixel = new Color(image.getRGB(128, 128));

                if (index % 2 == 0) {
                    assertThat(pixel.getRed()).isGreaterThan(240);
                    assertThat(pixel.getBlue()).isLessThan(15);
                } else {
                    assertThat(pixel.getBlue()).isGreaterThan(240);
                    assertThat(pixel.getRed()).isLessThan(15);
                }
            }
        }
    }

    private MockMultipartFile createImage(String format, int width, int height, Color color) throws IOException {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);

        Graphics2D graphics = image.createGraphics();

        try {
            graphics.setColor(color);
            graphics.fillRect(0, 0, width, height);
        } finally {
            graphics.dispose();
        }

        try (ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            boolean encoded = ImageIO.write(
                    image,
                    format,
                    output
            );

            assertThat(encoded).isTrue();

            String contentType = "jpg".equals(format)
                    ? "image/jpeg"
                    : "image/" + format;

            return new MockMultipartFile(
                    "file",
                    "portrait." + format,
                    contentType,
                    output.toByteArray()
            );

        } finally {
            image.flush();
        }
    }

    private BufferedImage decode(byte[] content) throws IOException {
        try (ByteArrayInputStream input = new ByteArrayInputStream(content)) {
            BufferedImage image = ImageIO.read(input);

            assertThat(image).isNotNull();

            return image;
        }
    }
}