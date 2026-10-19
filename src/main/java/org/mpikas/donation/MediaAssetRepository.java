
package org.mpikas.donation;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface MediaAssetRepository
        extends JpaRepository<MediaAsset, Long> {

    // Public gallery: show only published media for one cause.
    List<MediaAsset>
    findByCauseSlugAndPublishedTrueOrderByCreatedAtDesc(
            String causeSlug
    );

    // Admin dashboard: show all media for one cause.
    List<MediaAsset>
    findByCauseSlugOrderByCreatedAtDesc(
            String causeSlug
    );

    // Admin dashboard: show all media, newest first.
    List<MediaAsset> findAllByOrderByCreatedAtDesc();

    // Public gallery: show published photos and videos.
    List<MediaAsset>
    findByPublishedTrueOrderByCreatedAtDesc();
}
