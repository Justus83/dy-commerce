package com.dycommerce.media;

import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import jakarta.validation.constraints.NotNull;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api")
public class BusinessMediaController {
    private static final long MAX_UPLOAD_BYTES = 6L * 1024 * 1024;
    private static final long MAX_PIXELS = 24_000_000L;
    private static final int MAX_EDGE = 16_000;
    private static final int PREVIEW_EDGE = 2_000;
    private final JdbcTemplate jdbc;
    private final Path storageRoot;

    public BusinessMediaController(JdbcTemplate jdbc,
                                   @Value("${app.media.storage-dir:uploads}") String storageDirectory) {
        this.jdbc = jdbc;
        this.storageRoot = Path.of(storageDirectory).toAbsolutePath().normalize();
    }

    @PostMapping("/businesses/{businessId}/media/images")
    public MediaView upload(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID businessId,
                            @RequestParam("file") @NotNull MultipartFile file) {
        UUID userId = UUID.fromString(jwt.getSubject());
        requireCatalogAccess(userId, businessId);
        if (file.isEmpty() || file.getSize() > MAX_UPLOAD_BYTES) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose a JPEG or PNG image up to 6 MB");
        }

        String format;
        BufferedImage image;
        try {
            byte[] bytes = file.getBytes();
            try (ImageInputStream input = ImageIO.createImageInputStream(new ByteArrayInputStream(bytes))) {
                if (input == null) throw invalidImage();
                Iterator<ImageReader> readers = ImageIO.getImageReaders(input);
                if (!readers.hasNext()) throw invalidImage();
                ImageReader reader = readers.next();
                try {
                    reader.setInput(input, true, true);
                    format = reader.getFormatName().toLowerCase(java.util.Locale.ROOT);
                    if (!List.of("jpeg", "jpg", "png").contains(format)) throw invalidImage();
                    int width = reader.getWidth(0), height = reader.getHeight(0);
                    if (width <= 0 || height <= 0 || width > MAX_EDGE || height > MAX_EDGE || (long) width * height > MAX_PIXELS) {
                        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Image dimensions are too large");
                    }
                    image = reader.read(0);
                } finally {
                    reader.dispose();
                }
            }
        } catch (ResponseStatusException ex) {
            throw ex;
        } catch (IOException | RuntimeException ex) {
            if (ex instanceof ResponseStatusException status) throw status;
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The uploaded file is not a readable JPEG or PNG image");
        }

        boolean png = "png".equals(format);
        String extension = png ? ".png" : ".jpg";
        String contentType = png ? "image/png" : "image/jpeg";
        UUID imageId = UUID.randomUUID();
        String storageName = imageId + extension;
        Path businessDirectory = storageRoot.resolve(businessId.toString()).normalize();
        Path target = businessDirectory.resolve(storageName).normalize();
        if (!businessDirectory.startsWith(storageRoot) || !target.startsWith(businessDirectory)) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Image storage path is invalid");
        }

        Path temporary = null;
        try {
            Files.createDirectories(businessDirectory);
            temporary = Files.createTempFile(businessDirectory, imageId.toString(), ".tmp");
            BufferedImage normalized = normalizeImage(image, png);
            boolean written = ImageIO.write(normalized, png ? "png" : "jpeg", temporary.toFile());
            if (!written || Files.size(temporary) <= 0 || Files.size(temporary) > MAX_UPLOAD_BYTES) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The optimized image is too large; use an image under 6 MB");
            }
            try {
                Files.move(temporary, target, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException ex) {
                Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING);
            }
            long size = Files.size(target);
            jdbc.update("INSERT INTO business_media_images(id,business_id,storage_name,content_type,byte_size,uploaded_by) VALUES(?,?,?,?,?,?)",
                    imageId.toString(), businessId.toString(), storageName, contentType, size, userId.toString());
            return new MediaView(imageId, "/api/public-media/" + businessId + "/" + imageId, contentType, size);
        } catch (ResponseStatusException ex) {
            removeFiles(temporary, target);
            throw ex;
        } catch (Exception ex) {
            removeFiles(temporary, target);
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "The image could not be stored");
        }
    }

    @GetMapping("/public-media/{businessId}/{imageId}")
    public ResponseEntity<Resource> image(@PathVariable UUID businessId, @PathVariable UUID imageId) {
        StoredImage stored = jdbc.query("SELECT storage_name,content_type FROM business_media_images WHERE id=? AND business_id=?",
                (rs, n) -> new StoredImage(rs.getString(1), rs.getString(2)), imageId.toString(), businessId.toString())
                .stream().findFirst().orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Image not found"));
        Path businessDirectory = storageRoot.resolve(businessId.toString()).normalize();
        Path file = businessDirectory.resolve(stored.storageName()).normalize();
        if (!file.startsWith(businessDirectory) || !Files.isRegularFile(file)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Image not found");
        }
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(stored.contentType()))
                .contentLength(file.toFile().length())
                .cacheControl(CacheControl.maxAge(Duration.ofDays(365)).cachePublic().immutable())
                .header("X-Content-Type-Options", "nosniff")
                .body(new FileSystemResource(file));
    }

    private BufferedImage normalizeImage(BufferedImage source, boolean png) {
        double scale = Math.min(1d, (double) PREVIEW_EDGE / Math.max(source.getWidth(), source.getHeight()));
        int width = Math.max(1, (int) Math.round(source.getWidth() * scale));
        int height = Math.max(1, (int) Math.round(source.getHeight() * scale));
        BufferedImage output = new BufferedImage(width, height, png ? BufferedImage.TYPE_INT_ARGB : BufferedImage.TYPE_INT_RGB);
        var graphics = output.createGraphics();
        try {
            graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            graphics.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            if (!png) {
                graphics.setColor(java.awt.Color.WHITE);
                graphics.fillRect(0, 0, width, height);
            }
            graphics.drawImage(source, 0, 0, width, height, null);
        } finally {
            graphics.dispose();
            source.flush();
        }
        return output;
    }

    private void requireCatalogAccess(UUID userId, UUID businessId) {
        String role = jdbc.query("SELECT role FROM business_memberships WHERE business_id=? AND user_id=?",
                (rs, n) -> rs.getString(1), businessId.toString(), userId.toString()).stream().findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "Business membership is required"));
        if (!java.util.List.of("OWNER","ADMINISTRATOR","MANAGER").contains(role)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only an owner or manager can upload business images");
        }
    }

    private ResponseStatusException invalidImage() {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose a valid JPEG or PNG image");
    }

    private void removeFiles(Path temporary, Path target) {
        try { if (temporary != null) Files.deleteIfExists(temporary); } catch (IOException ignored) { }
        try { if (target != null) Files.deleteIfExists(target); } catch (IOException ignored) { }
    }

    public record MediaView(UUID id, String imageUrl, String contentType, long size) {}
    private record StoredImage(String storageName, String contentType) {}
}
