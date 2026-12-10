package com.neuedu.system.service.impl;

import com.neuedu.common.config.RuoYiConfig;
import com.neuedu.common.exception.ServiceException;
import com.neuedu.common.utils.DateUtils;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Iterator;
import java.util.Locale;
import java.util.UUID;

final class MerchantImages {
    private static final String UPLOAD_URL = "/profile/upload/";

    private MerchantImages() {
    }

    static boolean isUploadedImage(String image, String folder) {
        return image.matches(UPLOAD_URL + folder + "/\\d{4}/\\d{2}/\\d{2}/[a-f0-9-]{36}\\.(jpg|png)")
                && Files.isRegularFile(Paths.get(RuoYiConfig.getUploadPath(), image.substring(UPLOAD_URL.length())));
    }

    static String upload(MultipartFile file, String folder) {
        if (file.isEmpty() || file.getSize() > 5L * 1024 * 1024) {
            throw new ServiceException("请选择 5 MB 以内的 JPG 或 PNG 图片");
        }
        try (InputStream bytes = file.getInputStream(); ImageInputStream input = ImageIO.createImageInputStream(bytes)) {
            if (input == null) throw new ServiceException("图片无法读取");
            Iterator<ImageReader> readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) throw new ServiceException("图片无法读取");
            ImageReader reader = readers.next();
            try {
                reader.setInput(input);
                String format = reader.getFormatName().toLowerCase(Locale.ROOT);
                if (!"jpeg".equals(format) && !"png".equals(format)) {
                    throw new ServiceException("仅支持 JPG 或 PNG 图片");
                }
                if ((long) reader.getWidth(0) * reader.getHeight(0) > 16_000_000L) {
                    throw new ServiceException("图片尺寸过大");
                }
                String path = folder + "/" + DateUtils.datePath() + "/" + UUID.randomUUID()
                        + ("jpeg".equals(format) ? ".jpg" : ".png");
                Path target = Paths.get(RuoYiConfig.getUploadPath(), path);
                Files.createDirectories(target.getParent());
                try {
                    if (!ImageIO.write(reader.read(0), format, target.toFile())) {
                        throw new IOException("Image writer unavailable");
                    }
                } catch (IOException e) {
                    Files.deleteIfExists(target);
                    throw e;
                }
                return UPLOAD_URL + path;
            } finally {
                reader.dispose();
            }
        } catch (IOException e) {
            throw new ServiceException("图片读取或保存失败，请重试");
        }
    }
}
