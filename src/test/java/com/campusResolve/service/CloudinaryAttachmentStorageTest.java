package com.campusResolve.service;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

class CloudinaryAttachmentStorageTest {

    @Test
    void createsSignedAuthenticatedDeliveryUrls() {
        CloudinaryAttachmentStorage storage = new CloudinaryAttachmentStorage(
                "test-cloud", "test-key", "test-secret");

        String url = storage.downloadUrl("complaints/240001/evidence.png", 1L);

        assertTrue(url.startsWith("https://res.cloudinary.com/test-cloud/image/authenticated/"));
        assertTrue(url.contains("/complaints/240001/evidence.png"));
        assertTrue(url.contains("s--"));
    }
}
