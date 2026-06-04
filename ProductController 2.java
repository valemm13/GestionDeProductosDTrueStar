package co.com.dtruestar.ecommerce.controller;

import java.util.List;
import java.util.UUID;

import co.com.dtruestar.ecommerce.domain.Product;
import co.com.dtruestar.ecommerce.domain.dto.ProductBasicUpdateDTO;
import co.com.dtruestar.ecommerce.domain.dto.ProductCreateRequestDTO;
import co.com.dtruestar.ecommerce.domain.dto.ProductUpdateRequestDTO;
import co.com.dtruestar.ecommerce.service.ProductService;
import com.fasterxml.jackson.databind.ObjectMapper;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

import org.springframework.data.domain.Slice;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/products")
@RequiredArgsConstructor
public class ProductController {

    private final ProductService productService;
    private final ObjectMapper objectMapper;

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<Product> createProduct(
            @Valid @RequestPart("product") ProductCreateRequestDTO dto,
            @RequestPart(value = "image", required = false) MultipartFile image
    ) {
        Product created = productService.createProductWithVariants(dto, image);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @GetMapping
    public ResponseEntity<Slice<Product>> getAll(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "15") int size,
            @RequestParam(defaultValue = "name") String sort
    ) {
        return ResponseEntity.ok(productService.findAllProducts(page, size, sort));
    }

    @GetMapping("/{id}")
    public ResponseEntity<Product> getById(@PathVariable UUID id) {
        return ResponseEntity.ok(productService.findById(id));
    }

    @GetMapping("/category/{categoryId}")
    public ResponseEntity<Slice<Product>> getProductsByCategory(
            @PathVariable UUID categoryId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "15") int size,
            @RequestParam(defaultValue = "name") String sort
    ) {
        return ResponseEntity.ok(productService.findProductsByCategory(categoryId, page, size, sort));
    }

    @GetMapping("/featured")
    public ResponseEntity<Slice<Product>> getFeaturedProducts(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "999") int size,
            @RequestParam(defaultValue = "name") String sort
    ) {
        return ResponseEntity.ok(productService.findFeaturedProducts(page, size, sort));
    }

    @GetMapping("/featured/public")
    public ResponseEntity<Slice<Product>> getFeaturedProductsPublic(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "12") int size,
            @RequestParam(defaultValue = "name") String sort
    ) {
        return ResponseEntity.ok(productService.findFeaturedProducts(page, size, sort));
    }

    @PatchMapping("/{id}/featured")
    public ResponseEntity<Product> updateFeaturedStatus(
            @PathVariable UUID id,
            @RequestParam Boolean isFeatured
    ) {
        return ResponseEntity.ok(productService.updateFeaturedStatus(id, isFeatured));
    }

    @PatchMapping("/{id}/basic")
    public ResponseEntity<Product> updateProductBasic(
            @PathVariable UUID id,
            @Valid @RequestBody ProductBasicUpdateDTO dto
    ) {
        return ResponseEntity.ok(productService.updateProductBasic(id, dto));
    }

    @PutMapping("/{id}")
    public ResponseEntity<Product> updateProductWithVariants(
            @PathVariable UUID id,
            @Valid @RequestBody ProductUpdateRequestDTO dto
    ) {
        return ResponseEntity.ok(productService.updateProductWithVariants(id, dto));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable UUID id) {
        productService.delete(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/exists")
    public ResponseEntity<Boolean> checkProductExists(@RequestParam String name, @RequestParam UUID categoryId) {
        return ResponseEntity.ok(productService.productExistsByNameAndCategory(name, categoryId));
    }
}