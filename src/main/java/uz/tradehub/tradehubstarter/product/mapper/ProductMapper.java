package uz.tradehub.tradehubstarter.product.mapper;

import org.springframework.stereotype.Component;
import uz.tradehub.tradehubstarter.product.dto.ProductCreateRequest;
import uz.tradehub.tradehubstarter.product.dto.ProductResponse;
import uz.tradehub.tradehubstarter.product.Product;

@Component
public class ProductMapper {
    public Product toEntity(ProductCreateRequest request) {
        return new Product(
                request.name(),
                request.price(),
                request.stock(),
                request.details(),
                request.sku(),
                request.color(),
                request.weight(),
                request.brand(),
                request.model(),
                request.warrantyMonths(),
                request.country()
        );
    }

    public ProductResponse toResponse(Product product) {
        return new ProductResponse(
                product.getId(),
                product.getName(),
                product.getPrice(),
                product.getStock(),
                product.getCreatedAt(),
                product.getDetails(),
                product.getSku(),
                product.getColor(),
                product.getWeight(),
                product.getBrand(),
                product.getModel(),
                product.getWarrantyMonths(),
                product.getCountry(),
                product.getDiscount()
        );
    }

}
