package uz.tradehub.tradehubstarter.product;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import uz.tradehub.tradehubstarter.exception.ProductConflictException;
import uz.tradehub.tradehubstarter.exception.ProductNotFoundException;
import uz.tradehub.tradehubstarter.product.dto.ProductCreateRequest;
import uz.tradehub.tradehubstarter.product.dto.ProductResponse;
import uz.tradehub.tradehubstarter.product.dto.ProductUpdateRequest;
import uz.tradehub.tradehubstarter.product.mapper.ProductMapper;

@Service
@RequiredArgsConstructor
public class ProductService {
    private final ProductRepository productRepository;
    private final ProductMapper productMapper;

    @Transactional
    public ProductResponse create(ProductCreateRequest request) {
        if (productRepository.existsByName(request.name()))
            throw new ProductConflictException("Product with NAME " + request.name() + " already exists");

        if (productRepository.existsBySku(request.sku()))
            throw new ProductConflictException("Product with SKU " + request.sku() + " already exists");

        Product entity = productMapper.toEntity(request);
        Product savedEntity = productRepository.save(entity);
        return productMapper.toResponse(savedEntity);
    }

    @Transactional(readOnly = true)
    public ProductResponse getById(Long id) {
        Product byId = productRepository.findById(id)
                .orElseThrow(() -> new ProductNotFoundException(id));
        return productMapper.toResponse(byId);
    }

    @Transactional(readOnly = true)
    public Page<ProductResponse> getAll(Pageable pageable) {
        Page<Product> all = productRepository.findAll(pageable);
        return all.map(productMapper::toResponse);
    }

    @Transactional
    public ProductResponse update(Long id, ProductUpdateRequest req) {
        Product product = productRepository.findById(id).orElseThrow(() -> new ProductNotFoundException(id));

        if (productRepository.existsByNameAndIdNot(req.name(), product.getId()))
            throw new ProductConflictException("Product with NAME " + req.name() + " already exists");

        if (productRepository.existsBySkuAndIdNot(req.sku(), product.getId()))
            throw new ProductConflictException("Product with SKU " + req.sku() + " already exists");

        product.update(req.name(), req.price(), req.stock(), req.details(), req.sku(),
                req.color(), req.weight(), req.brand(), req.model(), req.warrantyMonths(), req.country());

        return productMapper.toResponse(product);
    }

    @Transactional
    public void delete(Long id) {
        Product product = productRepository.findById(id).orElseThrow(() -> new ProductNotFoundException(id));
        productRepository.delete(product);
    }
}
