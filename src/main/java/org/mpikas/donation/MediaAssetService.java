
package org.mpikas.donation;

import com.cloudinary.Cloudinary;
import com.cloudinary.utils.ObjectUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Service
public class MediaAssetService {

    private static final Set<String> ALLOWED_CAUSES = Set.of(
            "education",
            "healthcare",
            "sports",
            "women-empowerment",
            "community-welfare",
            "elderly-support",
            "hunger-relief",
            "livelihoods"
    );

    private static final long MAX_FILE_SIZE = 100L * 1024 * 1024;

    private final Cloudinary cloudinary;
    private final MediaAssetRepository mediaAssetRepository;

    @Value("${CLOUDINARY_CLOUD_NAME:}")
    private String cloudName;

    @Value("${CLOUDINARY_API_KEY:}")
    private String apiKey;

    @Value("${CLOUDINARY_API_SECRET:}")
    private String apiSecret;

    public MediaAssetService(
            Cloudinary cloudinary,
            MediaAssetRepository mediaAssetRepository) {
        this.cloudinary = cloudinary;
        this.mediaAssetRepository = mediaAssetRepository;
    }

    public Map<String, Object> createDirectUploadSignature(String causeSlug) {
        String normalizedCause = validateCause(causeSlug);
        validateCloudinaryCredentials();

        long timestamp = System.currentTimeMillis() / 1000L;
        String folder = "donation-platform/" + normalizedCause;

        Map<String, Object> parameters = ObjectUtils.asMap(
                "timestamp", timestamp,
                "folder", folder
        );

        String signature = cloudinary.apiSignRequest(parameters, apiSecret);

        return Map.of(
                "cloudName", cloudName,
                "apiKey", apiKey,
                "timestamp", timestamp,
                "folder", folder,
                "signature", signature
        );
    }

    /**
     * Verify a direct Cloudinary upload before saving its database record.
     */
    @Transactional
    public MediaAsset verifyAndSaveDirectUpload(
            String causeSlug,
            String title,
            String description,
            boolean published,
            String publicId,
            long version,
            String uploadSignature,
            String resourceType,
            long bytes) throws Exception {

        String normalizedCause = validateCause(causeSlug);
        validateCloudinaryCredentials();

        if (title == null || title.isBlank() || title.length() > 200) {
            throw new IllegalArgumentException("A valid media title is required.");
        }

        if (description != null && description.length() > 2000) {
            throw new IllegalArgumentException("Description is too long.");
        }

        if (bytes <= 0 || bytes > MAX_FILE_SIZE) {
            throw new IllegalArgumentException("The file must not exceed 100 MB.");
        }

        if (!"image".equals(resourceType) && !"video".equals(resourceType)) {
            throw new IllegalArgumentException("Only images and videos are allowed.");
        }

        String expectedFolder = "donation-platform/" + normalizedCause + "/";

        if (publicId == null || !publicId.startsWith(expectedFolder)) {
            throw new IllegalArgumentException("Invalid Cloudinary asset location.");
        }

        if (uploadSignature == null || uploadSignature.isBlank()) {
            throw new IllegalArgumentException("Cloudinary signature is missing.");
        }

        Map<String, Object> signedFields = ObjectUtils.asMap(
                "public_id", publicId,
                "version", version
        );

        String expectedSignature =
                cloudinary.apiSignRequest(signedFields, apiSecret);

        if (!MessageDigest.isEqual(
                expectedSignature.getBytes(StandardCharsets.UTF_8),
                uploadSignature.getBytes(StandardCharsets.UTF_8))) {
            throw new IllegalArgumentException(
                    "Cloudinary upload signature verification failed.");
        }

        Map<?, ?> details = cloudinary.api().resource(
                publicId,
                ObjectUtils.asMap("resource_type", resourceType)
        );

        Object verifiedPublicId = details.get("public_id");
        Object verifiedVersion = details.get("version");
        Object verifiedBytes = details.get("bytes");
        Object secureUrl = details.get("secure_url");
        Object verifiedResourceType = details.get("resource_type");

        if (verifiedPublicId == null
                || !publicId.equals(verifiedPublicId.toString())
                || verifiedVersion == null
                || Long.parseLong(verifiedVersion.toString()) != version
                || verifiedBytes == null
                || Long.parseLong(verifiedBytes.toString()) != bytes
                || verifiedResourceType == null
                || !resourceType.equals(verifiedResourceType.toString())
                || secureUrl == null
                || !secureUrl.toString().startsWith("https://")) {
            throw new IllegalArgumentException(
                    "Cloudinary asset verification failed.");
        }

        MediaAsset asset = new MediaAsset();
        asset.setCauseSlug(normalizedCause);
        asset.setTitle(title.trim());
        asset.setDescription(
                description == null || description.isBlank()
                        ? null : description.trim()
        );
        asset.setMediaType("video".equals(resourceType) ? "VIDEO" : "IMAGE");
        asset.setSourceType("CLOUDINARY");
        asset.setMediaUrl(secureUrl.toString());
        asset.setCloudinaryPublicId(publicId);
        asset.setPublished(published);

        return mediaAssetRepository.save(asset);
    }

    /**
     * Existing server-side upload method, retained for compatibility.
     */
    @Transactional
    public MediaAsset uploadMedia(
            MultipartFile file,
            String causeSlug,
            String title,
            String description,
            boolean published) throws IOException {

        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("Please select a file to upload.");
        }

        if (file.getSize() > MAX_FILE_SIZE) {
            throw new IllegalArgumentException(
                    "The file size must not exceed 100 MB.");
        }

        String normalizedCause = validateCause(causeSlug);

        if (title == null || title.isBlank()) {
            throw new IllegalArgumentException("A media title is required.");
        }

        String contentType = file.getContentType();

        if (contentType == null
                || !(contentType.startsWith("image/")
                || contentType.startsWith("video/"))) {
            throw new IllegalArgumentException(
                    "Only image and video files are allowed.");
        }

        String mediaType = contentType.startsWith("image/")
                ? "IMAGE" : "VIDEO";

        Map<?, ?> uploadResult = cloudinary.uploader().upload(
                file.getBytes(),
                ObjectUtils.asMap(
                        "resource_type", "auto",
                        "folder", "donation-platform/" + normalizedCause
                )
        );

        Object urlValue = uploadResult.get("secure_url");
        Object publicIdValue = uploadResult.get("public_id");

        if (urlValue == null || publicIdValue == null) {
            throw new IOException(
                    "Cloudinary did not return the expected upload details.");
        }

        MediaAsset asset = new MediaAsset();
        asset.setCauseSlug(normalizedCause);
        asset.setTitle(title.trim());
        asset.setDescription(
                description == null || description.isBlank()
                        ? null : description.trim()
        );
        asset.setMediaType(mediaType);
        asset.setSourceType("CLOUDINARY");
        asset.setMediaUrl(urlValue.toString());
        asset.setCloudinaryPublicId(publicIdValue.toString());
        asset.setPublished(published);

        return mediaAssetRepository.save(asset);
    }

    @Transactional
    public MediaAsset setPublished(Long id, boolean published) {
        MediaAsset asset = mediaAssetRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Media item not found."));

        asset.setPublished(published);
        return mediaAssetRepository.save(asset);
    }

    @Transactional
    public void deleteMediaAsset(Long id) throws IOException {
        MediaAsset asset = mediaAssetRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Media item not found."));

        if ("CLOUDINARY".equalsIgnoreCase(asset.getSourceType())) {
            String publicId = asset.getCloudinaryPublicId();

            if (publicId == null || publicId.isBlank()) {
                throw new IOException(
                        "Cloudinary public ID is missing. The database record was kept.");
            }

            String resourceType =
                    "VIDEO".equalsIgnoreCase(asset.getMediaType())
                            ? "video" : "image";

            Map<?, ?> result = cloudinary.uploader().destroy(
                    publicId,
                    ObjectUtils.asMap(
                            "resource_type", resourceType,
                            "invalidate", true
                    )
            );

            Object status = result.get("result");

            if (!"ok".equals(status) && !"not found".equals(status)) {
                throw new IOException(
                        "Cloudinary could not confirm deletion. "
                                + "The database record was kept.");
            }
        }

        mediaAssetRepository.delete(asset);
    }

    private String validateCause(String causeSlug) {
        if (causeSlug == null) {
            throw new IllegalArgumentException("Invalid cause selected.");
        }

        String normalizedCause = causeSlug.trim().toLowerCase(Locale.ROOT);

        if (!ALLOWED_CAUSES.contains(normalizedCause)) {
            throw new IllegalArgumentException("Invalid cause selected.");
        }

        return normalizedCause;
    }

    private void validateCloudinaryCredentials() {
        if (cloudName == null || cloudName.isBlank()
                || apiKey == null || apiKey.isBlank()
                || apiSecret == null || apiSecret.isBlank()) {
            throw new IllegalStateException(
                    "Cloudinary credentials are not configured.");
        }
    }
}
