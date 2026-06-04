package co.com.dtruestar.ecommerce.service;

import co.com.dtruestar.ecommerce.domain.ProductVariant;
import co.com.dtruestar.ecommerce.domain.dto.ProductVariantDiscountDTO;
import co.com.dtruestar.ecommerce.domain.dto.ProductVariantUpdateDTO;
import co.com.dtruestar.ecommerce.domain.dto.productVariant.ProductVariantResponseDTO;
import co.com.dtruestar.ecommerce.domain.mapper.ProductVariantMapper;
import co.com.dtruestar.ecommerce.exception.ResourceNotFoundException;
import co.com.dtruestar.ecommerce.repository.BrandRepository;
import co.com.dtruestar.ecommerce.repository.ColorRepository;
import co.com.dtruestar.ecommerce.repository.GaugeRepository;
import co.com.dtruestar.ecommerce.repository.ProductVariantRepository;
import co.com.dtruestar.ecommerce.repository.SizeRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

@Service
public class ProductVariantService {

    @Autowired
    private ProductVariantRepository productVariantRepository;

    @Autowired
    private BrandRepository brandRepository;

    @Autowired
    private ColorRepository colorRepository;

    @Autowired
    private SizeRepository sizeRepository;

    @Autowired
    private GaugeRepository gaugeRepository;

    @Autowired
    private ProductVariantMapper mapper;

    public ProductVariantResponseDTO toDto(ProductVariant v) {
        return mapper.toDto(v);
    }

    public Slice<ProductVariant> findAll(int page, int size, String sort) {
        Pageable pageable = PageRequest.of(page, size, Sort.by(sort));
        return productVariantRepository.findAll(pageable);
    }

    public ProductVariant findById(UUID id) {
        return productVariantRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Variante de producto no encontrada con id: " + id));
    }

    @Transactional
    public ResponseEntity<ProductVariant> save(ProductVariant productVariant) {
        handleExistingProductVariant(productVariant);
        ProductVariant savedProductVariant = productVariantRepository.save(productVariant);
        return ResponseEntity.status(HttpStatus.CREATED.value()).body(savedProductVariant);
    }

    @Transactional
    public ProductVariant updateVariant(UUID id, ProductVariantUpdateDTO dto) {
        ProductVariant variant = findById(id);
        updateVariantFields(variant, dto);
        return productVariantRepository.save(variant);
    }

    public void delete(UUID id) {
        ProductVariant productVariant = findById(id);
        productVariantRepository.delete(productVariant);
    }

    @Transactional
    public ProductVariant changeStatus(UUID id, boolean status) {
        ProductVariant productVariant = findById(id);
        productVariant.setStatus(status);
        return productVariantRepository.save(productVariant);
    }

    @Transactional
    public ProductVariant uploadImage(UUID variantId, MultipartFile file) throws IOException {
        ProductVariant variant = findById(variantId);
        variant.setImage(file.getBytes());
        return productVariantRepository.save(variant);
    }

    /**
     * Carga la misma imagen a múltiples variantes de producto.
     * @param variantIds Lista de UUIDs de las variantes a actualizar.
     * @param file       El archivo de imagen (MultipartFile).
     * @return Número de variantes actualizadas con éxito.
     * @throws IOException Si ocurre un error al leer los bytes del archivo.
     */
    @Transactional
    public int uploadImageToMultipleVariants(List<UUID> variantIds, MultipartFile file) throws IOException {
        byte[] imageBytes = file.getBytes();
        int updatedCount = 0;

        for (UUID id : variantIds) {
            try {
                ProductVariant variant = findById(id);
                variant.setImage(imageBytes);
                productVariantRepository.save(variant);
                updatedCount++;
            } catch (ResourceNotFoundException e) {
                System.err.println(
                        "Advertencia: Variante no encontrada con ID: " + id + ". Continuando con la siguiente.");
            }
        }
        return updatedCount;
    }

    @Transactional
    public ProductVariant updateProductVariantDiscount(UUID variantId, ProductVariantDiscountDTO discountDTO) {
        ProductVariant variant = findById(variantId);
        validateDiscountDTO(discountDTO);
        applyDiscountToVariant(variant, discountDTO);
        return productVariantRepository.save(variant);
    }

    private void handleExistingProductVariant(ProductVariant productVariant) {
        if (productVariant.getId() != null) {
            ProductVariant existing = productVariantRepository.findById(productVariant.getId())
                    .orElse(null);

            if (existing != null) {
                if (productVariant.getDiscountPercentage() == null) {
                    productVariant.setDiscountPercentage(existing.getDiscountPercentage());
                }
                if (productVariant.getDiscountStartDate() == null) {
                    productVariant.setDiscountStartDate(existing.getDiscountStartDate());
                }
                if (productVariant.getDiscountEndDate() == null) {
                    productVariant.setDiscountEndDate(existing.getDiscountEndDate());
                }
            }
        }
    }

    private void updateVariantFields(ProductVariant variant, ProductVariantUpdateDTO dto) {
        if (dto.getDescription() != null) {
            variant.setDescription(dto.getDescription());
        }

        if (dto.getPrice() != null) {
            variant.setPrice(dto.getPrice());
        }
        if (dto.getCost() != null) {
            variant.setCost(dto.getCost());
        }
        if (dto.getStock() != null) {
            variant.setStock(dto.getStock());
        }
        if (dto.getStatus() != null) {
            variant.setStatus(dto.getStatus());
        }
    }

    private void validateDiscountDTO(ProductVariantDiscountDTO discountDTO) {
        if (discountDTO.getDiscountPercentage() != null) {
            if (discountDTO.getDiscountPercentage().compareTo(BigDecimal.ZERO) < 0 ||
                    discountDTO.getDiscountPercentage().compareTo(BigDecimal.valueOf(100)) > 0) {
                throw new IllegalArgumentException("El porcentaje de descuento debe estar entre 0 y 100.");
            }
        }

        if (discountDTO.getDiscountStartDate() != null && discountDTO.getDiscountEndDate() != null) {
            if (discountDTO.getDiscountStartDate().isAfter(discountDTO.getDiscountEndDate())) {
                throw new IllegalArgumentException(
                        "La fecha de inicio no puede ser posterior a la fecha de fin del descuento.");
            }
        }
    }

    private void applyDiscountToVariant(ProductVariant variant, ProductVariantDiscountDTO discountDTO) {
        if (discountDTO.getDiscountPercentage() == null
                || discountDTO.getDiscountPercentage().compareTo(BigDecimal.ZERO) <= 0) {
            variant.setDiscountPercentage(null);
            variant.setDiscountStartDate(null);
            variant.setDiscountEndDate(null);
        } else {
            variant.setDiscountPercentage(discountDTO.getDiscountPercentage());
            variant.setDiscountStartDate(discountDTO.getDiscountStartDate());
            variant.setDiscountEndDate(discountDTO.getDiscountEndDate());
        }
    }

    /**
     * Obtiene los bytes de la imagen asociada a una variante de producto por su ID.
     * @param id
     * @return
     */
    @Transactional(readOnly = true)
    public byte[] getImageBytes(UUID id) {
        ProductVariant variant = findById(id);
        return variant.getImage();
    }
}