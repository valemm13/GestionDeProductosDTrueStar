package co.com.dtruestar.ecommerce.service;

import java.io.IOException;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

import co.com.dtruestar.ecommerce.domain.*;
import co.com.dtruestar.ecommerce.domain.dto.*;
import co.com.dtruestar.ecommerce.exception.ResourceNotFoundException;
import co.com.dtruestar.ecommerce.repository.*;

import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
@RequiredArgsConstructor
public class ProductService {

    private final ProductRepository productRepository;
    private final CategoryRepository categoryRepository;
    private final BrandRepository brandRepository;
    private final ColorRepository colorRepository;
    private final SizeRepository sizeRepository;
    private final GaugeRepository gaugeRepository;

    @Transactional
    public Product createProductWithVariants(ProductCreateRequestDTO dto, MultipartFile image) {
        validateCreate(dto);

        String name = dto.getName().trim();
        if (productRepository.existsByNameIgnoreCaseAndCategoryId(name, dto.getCategoryId())) {
            throw new IllegalStateException("Ya existe un producto con el mismo nombre en la categoría seleccionada.");
        }

        Category category = categoryRepository.findById(dto.getCategoryId())
                .orElseThrow(() -> new ResourceNotFoundException("Categoría no encontrada con id: " + dto.getCategoryId()));

        Product product = new Product();
        product.setName(name);
        product.setDescription(dto.getDescription());
        product.setCategory(category);
        product.setIsFeatured(dto.isFeatured());

        Product savedProduct = productRepository.save(product);

        byte[] imageBytes = (image != null && !image.isEmpty()) ? readBytes(image) : null;

        List<ProductVariant> variants = new ArrayList<>();
        for (int i = 0; i < dto.getSubProducts().size(); i++) {
            ProductCreateRequestDTO.SubProductDTO v = dto.getSubProducts().get(i);

            Brand brand = resolveBrand(v.getBrandId(), name);

            ProductVariant variant = new ProductVariant();
            variant.setProduct(savedProduct);
            variant.setBrand(brand);
            variant.setDescription(v.getDescription());
            variant.setPrice(v.getPrice());
            variant.setCost(v.getCost());
            variant.setStock(v.getStock());
            variant.setStatus(true);

            if (v.getColorId() != null) {
                variant.setColor(colorRepository.findById(v.getColorId())
                        .orElseThrow(() -> new ResourceNotFoundException("Color no encontrado: " + v.getColorId())));
            }
            if (v.getSizeId() != null) {
                variant.setSize(sizeRepository.findById(v.getSizeId())
                        .orElseThrow(() -> new ResourceNotFoundException("Size no encontrado: " + v.getSizeId())));
            }
            if (v.getGaugeId() != null) {
                variant.setGauge(gaugeRepository.findById(v.getGaugeId())
                        .orElseThrow(() -> new ResourceNotFoundException("Gauge no encontrado: " + v.getGaugeId())));
            }

            if (imageBytes != null && i == 0) variant.setImage(imageBytes);
            variants.add(variant);
        }

        savedProduct.setVariants(variants);
        return productRepository.save(savedProduct);
    }

    private void validateCreate(ProductCreateRequestDTO dto) {
        if (dto.getName() == null || dto.getName().isBlank()) throw new IllegalArgumentException("El nombre es obligatorio.");
        if (dto.getCategoryId() == null) throw new IllegalArgumentException("La categoría es obligatoria.");
        if (dto.getSubProducts() == null || dto.getSubProducts().isEmpty()) throw new IllegalArgumentException("Debe tener al menos una variante.");
    }

    private byte[] readBytes(MultipartFile file) {
        try {
            return file.getBytes();
        } catch (IOException e) {
            throw new IllegalStateException("No se pudo leer la imagen.", e);
        }
    }

    private Brand resolveBrand(UUID brandId, String fallbackName) {
        if (brandId != null) {
            return brandRepository.findById(brandId)
                    .orElseThrow(() -> new ResourceNotFoundException("Brand no encontrado: " + brandId));
        }

        String normalized = (fallbackName == null ? "" : fallbackName.trim());
        if (normalized.isBlank()) throw new IllegalArgumentException("Brand es obligatorio si no envías brandId.");

        return brandRepository.findByBrandIgnoreCase(normalized)
                .orElseGet(() -> {
                    Brand b = new Brand();
                    b.setBrand(normalized);
                    return brandRepository.save(b);
                });
    }

    @Transactional(readOnly = true)
    public Slice<Product> findAllProducts(int page, int size, String sort) {
        return productRepository.findAll(PageRequest.of(page, size, Sort.by(sort)));
    }

    @Transactional(readOnly = true)
    public Product findById(UUID id) {
        return productRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Producto no encontrado: " + id));
    }

    @Transactional
    public void delete(UUID id) {
        try {
            productRepository.delete(findById(id));
        } catch (DataIntegrityViolationException e) {
            throw new IllegalStateException("No se puede eliminar el producto porque está referenciado por otros registros.");
        }
    }

    @Transactional
    public Product updateFeaturedStatus(UUID productId, Boolean isFeatured) {
        Product p = findById(productId);
        p.setIsFeatured(Boolean.TRUE.equals(isFeatured));
        return productRepository.save(p);
    }

    @Transactional(readOnly = true)
    public Slice<Product> findFeaturedProducts(int page, int size, String sort) {
        Pageable pageable = PageRequest.of(page, size, Sort.by(sort));
        return productRepository.findFeaturedProducts(pageable);
    }

    @Transactional
    public Product updateProductWithVariants(UUID productId, ProductUpdateRequestDTO dto) {
        Product product = findById(productId);

        Category category = categoryRepository.findById(dto.getCategoryId())
                .orElseThrow(() -> new ResourceNotFoundException("Categoría no encontrada: " + dto.getCategoryId()));

        product.setName(dto.getName());
        product.setDescription(dto.getDescription());
        product.setCategory(category);
        product.setIsFeatured(dto.isFeatured());

        Map<UUID, ProductVariant> current = product.getVariants().stream()
                .collect(Collectors.toMap(ProductVariant::getId, Function.identity()));

        List<ProductVariant> next = new ArrayList<>();
        if (dto.getVariants() != null) {
            for (ProductVariantUpdateDTO v : dto.getVariants()) {
                ProductVariant variant = current.remove(v.getId());
                if (variant == null) {
                    variant = new ProductVariant();
                    variant.setProduct(product);
                }
                applyVariantUpdate(variant, v);
                next.add(variant);
            }
        }

        product.getVariants().clear();
        product.getVariants().addAll(next);

        return productRepository.save(product);
    }

    private void applyVariantUpdate(ProductVariant variant, ProductVariantUpdateDTO dto) {
        variant.setPrice(dto.getPrice());
        variant.setCost(dto.getCost());
        variant.setStock(dto.getStock());
        variant.setStatus(dto.getStatus());

        if (dto.getBrandId() != null) variant.setBrand(brandRepository.findById(dto.getBrandId()).orElse(null));
        if (dto.getColorId() != null) variant.setColor(colorRepository.findById(dto.getColorId()).orElse(null));
        if (dto.getSizeId() != null) variant.setSize(sizeRepository.findById(dto.getSizeId()).orElse(null));
        if (dto.getGaugeId() != null) variant.setGauge(gaugeRepository.findById(dto.getGaugeId()).orElse(null));
    }

    @Transactional
    public Product updateProductBasic(UUID id, ProductBasicUpdateDTO dto) {
        Product product = findById(id);

        if (dto.getName() != null && !dto.getName().isBlank()) product.setName(dto.getName().trim());
        if (dto.getDescription() != null) product.setDescription(dto.getDescription().trim());
        if (dto.getIsFeatured() != null) product.setIsFeatured(dto.getIsFeatured());

        return productRepository.save(product);
    }

    @Transactional(readOnly = true)
    public Slice<Product> findProductsByCategory(UUID categoryId, int page, int size, String sort) {
        if (!categoryRepository.existsById(categoryId)) throw new ResourceNotFoundException("Categoría no encontrada: " + categoryId);
        return productRepository.findByCategoryId(categoryId, PageRequest.of(page, size, Sort.by(sort)));
    }

    @Transactional(readOnly = true)
    public boolean productExistsByNameAndCategory(String name, UUID categoryId) {
        return productRepository.existsByNameIgnoreCaseAndCategoryId(name, categoryId);
    }
}