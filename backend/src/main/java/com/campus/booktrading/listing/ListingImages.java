package com.campus.booktrading.listing;

import com.campus.booktrading.auth.model.CurrentUser;
import com.campus.booktrading.common.exception.BusinessException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.ImageIO;
import javax.imageio.stream.MemoryCacheImageInputStream;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.*;
import java.util.UUID;

import static com.campus.booktrading.common.response.ErrorCode.*;

@Service
public class ListingImages {
    private static final int MAX_BYTES = 5 * 1024 * 1024;
    private static final long MAX_PIXELS = 32_000_000;
    private static final Logger log = LoggerFactory.getLogger(ListingImages.class);

    private final JdbcTemplate jdbc;
    private final ListingAccess access;
    private final ListingWriteAccess writeAccess;
    private final TransactionTemplate transactions;
    private final Path directory;

    public ListingImages(JdbcTemplate jdbc, ListingAccess access, ListingWriteAccess writeAccess,
                         TransactionTemplate transactions,
                         @Value("${app.images.directory:./data/listing-images}") String directory) {
        this.jdbc = jdbc;
        this.access = access;
        this.writeAccess = writeAccess;
        this.transactions = transactions;
        this.directory = Path.of(directory).toAbsolutePath().normalize();
    }

    public Upload upload(String session, MultipartFile file) throws IOException {
        if (file.isEmpty() || file.getSize() > MAX_BYTES) {
            throw new BusinessException(VALIDATION_ERROR, "请选择大小在 1 字节至 5 MB 之间的图片");
        }

        String type = file.getContentType();
        String format = switch (type == null ? "" : type) {
            case "image/jpeg" -> "JPEG";
            case "image/png" -> "PNG";
            default -> throw new BusinessException(UNSUPPORTED_MEDIA_TYPE, "只支持 JPG 和 PNG 图片");
        };
        byte[] bytes = file.getBytes();
        Dimensions size = validateImage(bytes, format);

        Files.createDirectories(directory);
        String key = UUID.randomUUID().toString();
        Path saved = directory.resolve(key);
        Path staging = Files.createTempFile(directory, "upload-", ".tmp");
        try {
            Files.write(staging, bytes);
            Files.move(staging, saved, StandardCopyOption.ATOMIC_MOVE);
        } finally {
            deleteFile(staging);
        }

        // 事务尚未注册回调时也要补偿。提交结果未知时保留文件，以免数据库记录失去引用。
        boolean[] registered = {false};
        try {
            return transactions.execute(transaction -> {
                TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                    @Override
                    public void afterCompletion(int status) {
                        if (status == STATUS_ROLLED_BACK) {
                            deleteFile(saved);
                        }
                    }
                });
                registered[0] = true;
                CurrentUser user = writeAccess.lockAndRequireStudent(session);
                Long id = jdbc.queryForObject("""
                        INSERT INTO public.textbook_photos (uploader_id, storage_key, content_type, size_bytes)
                        VALUES (?, ?, ?, ?) RETURNING id
                        """, Long.class, user.id(), key, type, bytes.length);
                return new Upload(id, size.width(), size.height(), bytes.length, url(id));
            });
        } finally {
            if (!registered[0]) {
                deleteFile(saved);
            }
        }
    }

    @Transactional(readOnly = true)
    public Image read(long id, CurrentUser user) throws IOException {
        var records = jdbc.query("""
                SELECT p.uploader_id, p.listing_id, p.storage_key, p.content_type, l.status,
                       p.created_at > statement_timestamp() - interval '24 hours' AS fresh
                FROM public.textbook_photos p
                LEFT JOIN public.textbook_listings l ON l.id = p.listing_id
                WHERE p.id = ?
                """, (row, index) -> new StoredPhoto(row.getLong("uploader_id"),
                row.getObject("listing_id", Long.class), row.getString("storage_key"),
                row.getString("content_type"), row.getString("status"), row.getBoolean("fresh")), id);
        if (records.isEmpty()) {
            throw new BusinessException(RESOURCE_NOT_FOUND);
        }
        StoredPhoto photo = records.getFirst();
        boolean allowed = photo.listingId() == null
                ? photo.fresh() && user != null && user.id() == photo.uploaderId()
                : access.canRead(photo.listingId(), photo.uploaderId(), photo.status(), user);
        if (!allowed) {
            throw new BusinessException(RESOURCE_NOT_FOUND);
        }
        try {
            return new Image(photo.type(), Files.readAllBytes(filePath(photo.key())));
        } catch (NoSuchFileException e) {
            throw new BusinessException(RESOURCE_NOT_FOUND);
        }
    }

    Path filePath(String key) {
        Path path = directory.resolve(key).normalize();
        if (!directory.equals(path.getParent())) {
            throw new BusinessException(INTERNAL_ERROR);
        }
        return path;
    }

    @Scheduled(fixedDelay = 600_000, initialDelay = 600_000)
    public void expireTemporaryImages() {
        var expired = transactions.execute(transaction -> {
            writeAccess.lock();
            return jdbc.queryForList("""
                    DELETE FROM public.textbook_photos
                    WHERE id IN (
                        SELECT id FROM public.textbook_photos
                        WHERE listing_id IS NULL AND created_at <= statement_timestamp() - interval '24 hours'
                        ORDER BY created_at LIMIT 500
                    )
                    RETURNING storage_key
                    """, String.class);
        });
        expired.forEach(key -> deleteFile(filePath(key)));
    }

    private Dimensions validateImage(byte[] bytes, String format) {
        try (var input = new MemoryCacheImageInputStream(new ByteArrayInputStream(bytes))) {
            var readers = ImageIO.getImageReaders(input);
            if (readers.hasNext()) {
                var reader = readers.next();
                try {
                    if (format.equalsIgnoreCase(reader.getFormatName())) {
                        reader.setInput(input, true, true);
                        int width = reader.getWidth(0);
                        int height = reader.getHeight(0);
                        if (width > 0 && height > 0 && (long) width * height <= MAX_PIXELS) {
                            boolean[] warning = {false};
                            reader.addIIOReadWarningListener((source, message) -> warning[0] = true);
                            reader.read(0);
                            if (!warning[0]) {
                                return new Dimensions(width, height);
                            }
                        }
                    }
                } finally {
                    reader.dispose();
                }
            }
        } catch (IOException | IllegalArgumentException e) {
            throw new BusinessException(VALIDATION_ERROR, "图片无法解码，请重新选择");
        }
        throw new BusinessException(VALIDATION_ERROR, "图片损坏、格式与文件类型不符或像素过大");
    }

    private void deleteFile(Path path) {
        try {
            Files.deleteIfExists(path);
        } catch (IOException e) {
            log.warn("清理教材图片文件失败：{}", path.getFileName(), e);
        }
    }

    static String url(long id) {
        return "/api/v1/images/" + id;
    }

    public record Upload(long id, int width, int height, long sizeBytes, String url) {}
    public record Image(String type, byte[] bytes) {}
    private record Dimensions(int width, int height) {}
    private record StoredPhoto(long uploaderId, Long listingId, String key, String type, String status, boolean fresh) {}
}
