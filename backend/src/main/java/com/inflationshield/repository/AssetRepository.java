package com.inflationshield.repository;

import com.inflationshield.domain.Asset;
import com.inflationshield.domain.MutualFund;
import com.inflationshield.domain.Stock;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface AssetRepository extends JpaRepository<Asset, Long> {

    @Query("select f from MutualFund f where upper(f.schemeCode) = upper(?1)")
    List<MutualFund> findFundsByScheme(String schemeCode);

    @Query("select s from Stock s")
    List<Stock> findAllStocks();

    @Query("select f from MutualFund f")
    List<MutualFund> findAllFunds();
}
