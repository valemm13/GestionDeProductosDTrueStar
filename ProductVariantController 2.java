package co.com.dtruestar.ecommerce.controller;

import co.com.dtruestar.ecommerce.domain.ProductVariant;
import co.com.dtruestar.ecommerce.domain.dto.productVariant.ProductVariantResponseDTO;
import co.com.dtruestar.ecommerce.domain.mapper.ProductVariantMapper;
import co.com.dtruestar.ecommerce.service.ProductVariantService;
import co.com.dtruestar.ecommerce.domain.dto.ProductVariantCreateDTO;
import co.com.dtruestar.ecommerce.domain.dto.ProductVariantDiscountDTO;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Slice;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import java.io.IOException;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/product-variants")
@RequiredArgsConstructor
public class ProductVariantController {

    private static final List<String> ALLOWED_CONTENT_TYPES =
            List.of("image/jpeg", "image/png", "image/webp");
    private static final long MAX_FILE_SIZE_BYTES = 5 * 1024 * 1024;
    private final ProductVariantService productVariantService;

    @PostMapping("/{id}/image")
    public ResponseEntity<String> uploadImage(@PathVariable UUID id, @RequestParam("image") MultipartFile file) {
        try {
            productVariantService.uploadImage(id, file);
            return ResponseEntity.ok("Imagen subida con éxito para la variante " + id);
        } catch (IOException e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Error al subir la imagen.");
        }
    }

    @GetMapping
    public ResponseEntity<Slice<ProductVariantResponseDTO>> getAll(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "15") int size,
            @RequestParam(defaultValue = "id") String sort) {

        Slice<ProductVariant> variants = productVariantService.findAll(page, size, sort);
        return ResponseEntity.ok(variants.map(productVariantService::toDto));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ProductVariant> getById(@PathVariable UUID id) {
        ProductVariant variant = productVariantService.findById(id);
        return ResponseEntity.ok(variant);
    }

    @PostMapping
    public ResponseEntity<ProductVariant> create(@Valid @RequestBody ProductVariant product) {
        return productVariantService.save(product);
    }

    @PutMapping("/{id}/status")
    public ResponseEntity<ProductVariant> changeStatus(@PathVariable UUID id, @RequestParam boolean status) {
        ProductVariant updatedVariant = productVariantService.changeStatus(id, status);
        return ResponseEntity.ok(updatedVariant);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable UUID id) {
        productVariantService.delete(id);
        return ResponseEntity.noContent().build();
    }

    private void validateImage(MultipartFile file) throws IllegalStateException {
        if (file.isEmpty()) {
            throw new IllegalStateException("El archivo de imagen está vacío.");
        }

        if (!ALLOWED_CONTENT_TYPES.contains(file.getContentType())) {
            throw new IllegalStateException("Tipo de archivo no permitido. Solo se aceptan JPEG, PNG o WEBP.");
        }

        if (file.getSize() > MAX_FILE_SIZE_BYTES) {
            long maxMb = MAX_FILE_SIZE_BYTES / (1024 * 1024);
            throw new IllegalStateException("La imagen excede el tamaño máximo permitido (" + maxMb + "MB).");
        }
    }

    @PostMapping("/bulk-image-upload")
    public ResponseEntity<String> uploadImageToMultipleVariants(
            @RequestParam("ids") List<UUID> variantIds,
            @RequestParam("image") MultipartFile file) {

        if (variantIds == null || variantIds.isEmpty()) {
            return ResponseEntity.badRequest().body("Debe proporcionar al menos un ID de variante.");
        }

        try {
            validateImage(file);
            int count = productVariantService.uploadImageToMultipleVariants(variantIds, file);
            return ResponseEntity.ok(count + " imágenes subidas y variantes actualizadas con éxito.");

        } catch (IllegalStateException e) {
            return ResponseEntity.badRequest().body(e.getMessage());
        } catch (IOException e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Error al subir la imagen.");
        }
    }

    @PatchMapping("/{id}/discount")
    public ResponseEntity<ProductVariant> updateDiscount(
            @PathVariable UUID id,
            @Valid @RequestBody ProductVariantDiscountDTO discountDTO) {
        ProductVariant updatedVariant = productVariantService.updateProductVariantDiscount(id, discountDTO);
        return ResponseEntity.ok(updatedVariant);
    }

    @GetMapping("/{id}/image")
    public ResponseEntity<byte[]> getImage(@PathVariable UUID id) {
        byte[] img = productVariantService.getImageBytes(id);
        if (img == null || img.length == 0) return ResponseEntity.notFound().build();

        return ResponseEntity.ok()
                .header("Content-Type", "image/jpeg")
                .header("Cache-Control", "public, max-age=604800, immutable")
                .body(img);
    }
}