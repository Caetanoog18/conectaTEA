package com.github.caetanoog18.conectatea.student.application;

import com.github.caetanoog18.conectatea.student.application.exception.InvalidStudentPortraitException;
import com.github.caetanoog18.conectatea.student.application.exception.StudentPortraitTooLargeException;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.ImageIO;
import javax.imageio.ImageReadParam;
import javax.imageio.ImageReader;
import javax.imageio.stream.MemoryCacheImageInputStream;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Iterator;

@Component
public class StudentPortraitImageProcessor {
    private static final long MAX_FILE_SIZE = 2L * 1024 * 1024;
    private static final int MAX_IMAGE_DIMENSION = 6000;
    private static final long MAX_IMAGE_PIXELS = 16_000_000L;
    private static final int PORTRAIT_SIZE = 256;
    private static final int SUBSAMPLING_SIZE = 512;
    private static final String OUTPUT_FORMAT = "jpg";

    public byte[] normalize(MultipartFile file) {
        validateFile(file);

        try (
                InputStream stream = file.getInputStream();
                MemoryCacheImageInputStream input =
                        new MemoryCacheImageInputStream(stream)
        ) {
            BufferedImage source = readImage(input);

            try {
                BufferedImage portrait = resizeImage(source);

                try {
                    return encodeImage(portrait);
                } finally {
                    portrait.flush();
                }
            } finally {
                source.flush();
            }

        } catch (IOException | IllegalArgumentException exception) {
            throw new InvalidStudentPortraitException("Unable to process student portrait", exception);
        }
    }

    private void validateFile(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new InvalidStudentPortraitException("Student portrait is required");
        }

        if (file.getSize() > MAX_FILE_SIZE) {
            throw new StudentPortraitTooLargeException();
        }
    }

    private BufferedImage readImage(MemoryCacheImageInputStream input) throws IOException {
        Iterator<ImageReader> readers = ImageIO.getImageReaders(input);

        if (!readers.hasNext()) {
            throw new InvalidStudentPortraitException("Unsupported image format");
        }

        ImageReader reader = readers.next();

        try {
            validateFormat(reader.getFormatName());

            reader.setInput(input, true, true);

            int width = reader.getWidth(0);
            int height = reader.getHeight(0);

            validateDimensions(width, height);

            ImageReadParam parameters = createReadParameters(reader, width, height);

            BufferedImage image = reader.read(0, parameters);

            if (image == null) {
                throw new InvalidStudentPortraitException(
                        "Unable to decode student portrait"
                );
            }

            return image;

        } finally {
            reader.dispose();
        }
    }

    private void validateFormat(String format) {
        boolean supported = "JPEG".equalsIgnoreCase(format) || "PNG".equalsIgnoreCase(format);
        if (!supported) {
            throw new InvalidStudentPortraitException(
                    "Only JPEG and PNG images are supported"
            );
        }
    }

    private void validateDimensions(int width, int height) {
        if (width <= 0 || height <= 0) {
            throw new InvalidStudentPortraitException(
                    "Invalid image dimensions"
            );
        }

        if (width > MAX_IMAGE_DIMENSION
                || height > MAX_IMAGE_DIMENSION) {
            throw new InvalidStudentPortraitException(
                    "Image dimensions exceed the allowed limit"
            );
        }

        long pixels = (long) width * height;

        if (pixels > MAX_IMAGE_PIXELS) {
            throw new InvalidStudentPortraitException(
                    "Image exceeds the maximum pixel count"
            );
        }
    }

    private ImageReadParam createReadParameters(
            ImageReader reader,
            int width,
            int height
    ) {
        int size = Math.min(width, height);

        int positionX = (width - size) / 2;
        int positionY = (height - size) / 2;

        Rectangle sourceRegion = new Rectangle(
                positionX,
                positionY,
                size,
                size
        );

        ImageReadParam parameters = reader.getDefaultReadParam();

        parameters.setSourceRegion(sourceRegion);

        int scale = Math.max(
                1,
                size / SUBSAMPLING_SIZE
        );

        parameters.setSourceSubsampling(
                scale,
                scale,
                0,
                0
        );

        return parameters;
    }

    private BufferedImage resizeImage(BufferedImage source) {
        BufferedImage portrait = new BufferedImage(
                PORTRAIT_SIZE,
                PORTRAIT_SIZE,
                BufferedImage.TYPE_INT_RGB
        );

        Graphics2D graphics = portrait.createGraphics();

        try {
            graphics.setRenderingHint(
                    RenderingHints.KEY_INTERPOLATION,
                    RenderingHints.VALUE_INTERPOLATION_BICUBIC
            );

            graphics.setRenderingHint(
                    RenderingHints.KEY_RENDERING,
                    RenderingHints.VALUE_RENDER_QUALITY
            );

            graphics.setColor(Color.WHITE);

            graphics.fillRect(
                    0,
                    0,
                    PORTRAIT_SIZE,
                    PORTRAIT_SIZE
            );

            graphics.drawImage(
                    source,
                    0,
                    0,
                    PORTRAIT_SIZE,
                    PORTRAIT_SIZE,
                    null
            );

            return portrait;

        } finally {
            graphics.dispose();
        }
    }

    private byte[] encodeImage(BufferedImage portrait) throws IOException {
        try (ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            boolean encoded = ImageIO.write(portrait, OUTPUT_FORMAT, output);

            if (!encoded) {
                throw new IOException("JPEG encoder is unavailable");
            }

            return output.toByteArray();
        }
    }
}