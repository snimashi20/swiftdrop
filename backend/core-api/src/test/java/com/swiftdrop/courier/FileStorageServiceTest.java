package com.swiftdrop.courier;

import com.swiftdrop.common.exception.BadRequestException;
import com.swiftdrop.common.exception.NotFoundException;
import com.swiftdrop.courier.service.FileStorageService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.core.io.Resource;
import org.springframework.mock.web.MockMultipartFile;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class FileStorageServiceTest {

    @TempDir
    Path tempDir;

    private FileStorageService fileStorageService;

    @BeforeEach
    void setUp() {
        fileStorageService = new FileStorageService(tempDir.toString());
    }

    @Test
    @DisplayName("Null or empty optional photo returns null")
    void store_nullOrEmptyFile_returnsNull() {
        assertNull(fileStorageService.store(null));

        MockMultipartFile emptyFile = new MockMultipartFile("photo", "empty.jpg", "image/jpeg", new byte[0]);
        assertNull(fileStorageService.store(emptyFile));
    }

    @Test
    @DisplayName("Valid JPEG and PNG files are stored and return proof path")
    void store_validImages_savesFileAndReturnsPath() throws Exception {
        MockMultipartFile jpeg = new MockMultipartFile("photo", "proof.jpg", "image/jpeg", "fake-jpeg".getBytes());
        String jpegPath = fileStorageService.store(jpeg);
        assertNotNull(jpegPath);
        assertTrue(jpegPath.startsWith("/api/v1/courier/proofs/"));
        assertTrue(jpegPath.endsWith(".jpg"));
        assertEquals(1L, Files.list(tempDir).count());

        MockMultipartFile png = new MockMultipartFile("photo", "proof.png", "image/png", "fake-png".getBytes());
        String pngPath = fileStorageService.store(png);
        assertNotNull(pngPath);
        assertTrue(pngPath.endsWith(".png"));
        assertEquals(2L, Files.list(tempDir).count());
    }

    @Test
    @DisplayName("Files larger than 5MB throw BadRequestException")
    void store_fileExceeding5Mb_throwsBadRequest() {
        byte[] oversized = new byte[5 * 1024 * 1024 + 1];
        MockMultipartFile file = new MockMultipartFile("photo", "big.jpg", "image/jpeg", oversized);

        BadRequestException ex = assertThrows(BadRequestException.class, () -> fileStorageService.store(file));
        assertEquals("File exceeds maximum allowed size of 5MB", ex.getMessage());
    }

    @Test
    @DisplayName("Unsupported MIME types (e.g. PDF, text) throw BadRequestException")
    void store_disallowedMimeType_throwsBadRequest() {
        MockMultipartFile pdf = new MockMultipartFile("photo", "doc.pdf", "application/pdf", "%PDF-1.4".getBytes());
        BadRequestException pdfEx = assertThrows(BadRequestException.class, () -> fileStorageService.store(pdf));
        assertEquals("Only JPEG and PNG images are allowed", pdfEx.getMessage());

        MockMultipartFile text = new MockMultipartFile("photo", "script.txt", "text/plain", "hello".getBytes());
        assertThrows(BadRequestException.class, () -> fileStorageService.store(text));
    }

    @Test
    @DisplayName("Stored delivery proof can be loaded back by filename")
    void loadProof_existingFile_returnsReadableResource() {
        MockMultipartFile jpeg = new MockMultipartFile("photo", "proof.jpg", "image/jpeg", "fake-jpeg".getBytes());
        String storedPath = fileStorageService.store(jpeg);
        String filename = storedPath.substring("/api/v1/courier/proofs/".length());

        Resource resource = fileStorageService.loadProof(filename);
        assertNotNull(resource);
        assertTrue(resource.exists());
        assertTrue(resource.isReadable());
    }

    @Test
    @DisplayName("Invalid or missing proof filename is rejected safely")
    void loadProof_invalidOrMissing_throwsExpectedException() {
        assertThrows(BadRequestException.class, () -> fileStorageService.loadProof("../secret.txt"));
        assertThrows(NotFoundException.class, () -> fileStorageService.loadProof("does-not-exist.jpg"));
    }

        @Test
    @DisplayName("Null MIME content type throws BadRequestException")
    void store_nullContentType_throwsBadRequest() {
        MockMultipartFile noType = new MockMultipartFile("photo", "file.bin", null, "data".getBytes());
        assertThrows(BadRequestException.class, () -> fileStorageService.store(noType));
    }

    @Test
    @DisplayName("storeDocument validates file and category, stores under category, and loads back")
    void storeAndLoadDocument_validAndInvalidCases() {
        // Null and empty file
        assertThrows(BadRequestException.class, () -> fileStorageService.storeDocument(null, "nic"));
        MockMultipartFile empty = new MockMultipartFile("nic", "a.jpg", "image/jpeg", new byte[0]);
        assertThrows(BadRequestException.class, () -> fileStorageService.storeDocument(empty, "nic"));

        // Null and invalid category
        MockMultipartFile validJpg = new MockMultipartFile("nic", "front.jpg", "image/jpeg", "jpg".getBytes());
        assertThrows(BadRequestException.class, () -> fileStorageService.storeDocument(validJpg, null));
        assertThrows(BadRequestException.class, () -> fileStorageService.storeDocument(validJpg, "../evil"));

        // Valid store + load
        String url = fileStorageService.storeDocument(validJpg, "nic");
        assertTrue(url.startsWith("/api/v1/courier/documents/nic/"));
        String filename = url.substring("/api/v1/courier/documents/nic/".length());

        Resource loaded = fileStorageService.loadDocument("nic", filename);
        assertTrue(loaded.exists());
        assertTrue(loaded.isReadable());
    }

    @Test
    @DisplayName("loadDocument rejects invalid paths and missing files")
    void loadDocument_invalidOrMissing_throwsExpectedException() {
        assertThrows(BadRequestException.class, () -> fileStorageService.loadDocument(null, "a.jpg"));
        assertThrows(BadRequestException.class, () -> fileStorageService.loadDocument("../bad", "a.jpg"));
        assertThrows(BadRequestException.class, () -> fileStorageService.loadDocument("nic", null));
        assertThrows(BadRequestException.class, () -> fileStorageService.loadDocument("nic", "../bad.jpg"));
        assertThrows(NotFoundException.class, () -> fileStorageService.loadDocument("nic", "missing.jpg"));
    }

    @Test
    @DisplayName("loadProof rejects null filename")
    void loadProof_nullFilename_throwsBadRequest() {
        assertThrows(BadRequestException.class, () -> fileStorageService.loadProof(null));
    }
}