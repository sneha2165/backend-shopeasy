package com.fashionapp.address.repository;

import com.fashionapp.address.entity.CustomerAddress;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface AddressRepository extends JpaRepository<CustomerAddress, Long> {

    List<CustomerAddress> findAllByUserIdOrderByIsDefaultDescUpdatedAtDesc(Long userId);

    Optional<CustomerAddress> findByIdAndUserId(Long id, Long userId);

    long countByUserId(Long userId);
}
