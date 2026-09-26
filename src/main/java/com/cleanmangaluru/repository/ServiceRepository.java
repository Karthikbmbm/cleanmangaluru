package com.cleanmangaluru.repository;

import com.cleanmangaluru.entity.Service;

import org.springframework.data.jpa.repository.JpaRepository;

public interface ServiceRepository extends JpaRepository<Service, Long> {

}