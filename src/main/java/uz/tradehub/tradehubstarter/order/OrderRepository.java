package uz.tradehub.tradehubstarter.order;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface OrderRepository extends JpaRepository<Order, Long> {
    @Override
    @EntityGraph(attributePaths = "product")
    Page<Order> findAll(Pageable pageable);

    @Query("SELECT o FROM Order o JOIN FETCH o.product WHERE o.id = :id")
    Optional<Order> findByIdWithProduct(@Param("id") Long id);

    @EntityGraph(attributePaths = {"product", "user"})
    Page<Order> findByUser_Username(
            String username, Pageable pageable
    );

    @EntityGraph(attributePaths = {"product", "user"})
    Optional<Order> findByIdAndUser_Username(
            Long id, String username
    );
}
