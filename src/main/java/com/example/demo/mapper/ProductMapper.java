package com.example.demo.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.demo.entity.Product;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface ProductMapper extends BaseMapper<Product> {

    @Update("UPDATE product SET stock = stock - 1, version = version + 1 " +
            "WHERE id = #{id} AND stock > 0")
    int deductStock(Long id);

    @Update("UPDATE product SET stock = #{stock}, version = 0 WHERE id = #{id}")
    int resetStock(Long id, Integer stock);
}
