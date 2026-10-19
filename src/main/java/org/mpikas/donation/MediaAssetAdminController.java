
package org.mpikas.donation;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.io.IOException;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Controller
public class MediaAssetAdminController {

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

    private final MediaAssetService mediaAssetService;
    private final MediaAssetRepository mediaAssetRepository;

    public MediaAssetAdminController(
            MediaAssetService mediaAssetService,
            MediaAssetRepository mediaAssetRepository) {
        this.mediaAssetService = mediaAssetService;
        this.mediaAssetRepository = mediaAssetRepository;
    }

    @GetMapping("/admin/media")
    public String mediaDashboard(Model model) {
        model.addAttribute(
                "mediaAssets",
                mediaAssetRepository.findAllByOrderByCreatedAtDesc()
        );

        model.addAttribute("causes", List.of(
                new CauseOption("education", "Education"),
                new CauseOption("healthcare", "Healthcare"),
                new CauseOption("sports", "Sports"),
                new CauseOption("women-empowerment", "Women Empowerment"),
                new CauseOption("community-welfare", "Community Welfare"),
                new CauseOption("elderly-support", "Elderly Support"),
                new CauseOption("hunger-relief", "Hunger Relief"),
                new CauseOption("livelihoods", "Livelihoods")
        ));

        return "admin-media";
    }

    /*
     * Returns a signed Cloudinary upload configuration.
     * This endpoint must remain accessible only to authenticated admins.
     */
    @PostMapping("/admin/media/direct-upload/signature")
    @ResponseBody
    public ResponseEntity<?> createUploadSignature(
            @RequestParam("causeSlug") String causeSlug) {

        try {
            Map<String, Object> signature =
                    mediaAssetService.createDirectUploadSignature(causeSlug);

            return ResponseEntity.ok(signature);
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest()
                    .body(Map.of("error", ex.getMessage()));
        } catch (RuntimeException ex) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "Unable to prepare the upload."));
        }
    }

    /*
     * Saves a completed upload only after verifying the asset with Cloudinary.
     * The client-supplied URL and public ID are not trusted by themselves.
     */
    @PostMapping("/admin/media/direct-upload/complete")
    @ResponseBody
    public ResponseEntity<?> completeDirectUpload(
            @RequestParam("causeSlug") String causeSlug,
            @RequestParam("title") String title,
            @RequestParam(value = "description", required = false) String description,
            @RequestParam(value = "published", defaultValue = "false") boolean published,
            @RequestParam("publicId") String publicId,
            @RequestParam("version") long version,
            @RequestParam("signature") String uploadSignature,
            @RequestParam("resourceType") String resourceType,
            @RequestParam("bytes") long bytes) {
        try {
            MediaAsset asset = mediaAssetService.verifyAndSaveDirectUpload(
                    causeSlug, title, description, published,
                    publicId, version, uploadSignature, resourceType, bytes);
            return ResponseEntity.ok(Map.of(
                    "success", true,
                    "message", "Media uploaded successfully.",
                    "id", asset.getId()));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().body(Map.of("error", ex.getMessage()));
        } catch (Exception ex) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "Unable to verify and save the upload."));
        }
    }

    @PostMapping("/admin/media/publish")
    public String publishMedia(
            @RequestParam("id") Long id,
            RedirectAttributes redirectAttributes) {
        return updatePublication(id, true, redirectAttributes);
    }

    @PostMapping("/admin/media/hide")
    public String hideMedia(
            @RequestParam("id") Long id,
            RedirectAttributes redirectAttributes) {
        return updatePublication(id, false, redirectAttributes);
    }

    private String updatePublication(
            Long id,
            boolean published,
            RedirectAttributes redirectAttributes) {
        try {
            mediaAssetService.setPublished(id, published);
            redirectAttributes.addFlashAttribute(
                    "successMessage",
                    published
                            ? "Media published successfully."
                            : "Media hidden from the public website."
            );
        } catch (IllegalArgumentException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        } catch (RuntimeException ex) {
            redirectAttributes.addFlashAttribute(
                    "errorMessage",
                    "Unable to update publication status."
            );
        }

        return "redirect:/admin/media";
    }

    @PostMapping("/admin/media/upload")
    public String uploadMedia(
            @RequestParam("file") MultipartFile file,
            @RequestParam("causeSlug") String causeSlug,
            @RequestParam("title") String title,
            @RequestParam(value = "description", required = false) String description,
            @RequestParam(value = "published", defaultValue = "false") boolean published,
            RedirectAttributes redirectAttributes) {
        try {
            mediaAssetService.uploadMedia(
                    file, causeSlug, title, description, published
            );
            redirectAttributes.addFlashAttribute(
                    "successMessage", "Media uploaded successfully."
            );
        } catch (IllegalArgumentException | IOException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        } catch (RuntimeException ex) {
            redirectAttributes.addFlashAttribute(
                    "errorMessage",
                    "Upload failed. Please check the application logs."
            );
        }

        return "redirect:/admin/media";
    }

    @PostMapping("/admin/media/delete")
    public String deleteMedia(
            @RequestParam("id") Long id,
            RedirectAttributes redirectAttributes) {
        try {
            mediaAssetService.deleteMediaAsset(id);
            redirectAttributes.addFlashAttribute(
                    "successMessage", "Media deleted from the website and storage."
            );
        } catch (IllegalArgumentException | IOException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        } catch (RuntimeException ex) {
            redirectAttributes.addFlashAttribute(
                    "errorMessage",
                    "Deletion failed. Please check the application logs."
            );
        }

        return "redirect:/admin/media";
    }

    public record CauseOption(String slug, String name) {
    }
}
