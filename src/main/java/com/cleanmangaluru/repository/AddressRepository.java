
package com.cleanmangaluru.repository;

import com.cleanmangaluru.entity.Address;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AddressRepository extends JpaRepository<Address, Long> {

    boolean existsByAddressIdAndUserId(Long addressId, Long userId);

    List<Address> findByUserId(Long userId);

    List<Address> findByUserIdAndDefaultAddressTrue(Long userId);
}
