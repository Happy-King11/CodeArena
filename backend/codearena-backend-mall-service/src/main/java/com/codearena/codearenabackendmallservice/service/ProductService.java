package com.codearena.codearenabackendmallservice.service;

import com.codearena.codearenabackendcommon.common.*;
import com.codearena.codearenabackendcommon.exception.*;
import com.codearena.codearenabackendmodel.model.entity.*;
import com.codearena.codearenabackendmodel.model.vo.*;
import com.codearena.codearenabackendserviceclient.service.*;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.web.bind.annotation.*;
import javax.annotation.Resource;
import java.time.*;
import java.util.*;
import static com.codearena.codearenabackendcommon.exception.ThrowUtils.throwIf;
import static com.codearena.codearenabackendcommon.common.ErrorCode.*;
import com.codearena.codearenabackendmallservice.service.*;
import com.codearena.codearenabackendmodel.model.dto.mall.*;
import com.codearena.codearenabackendserviceclient.manager.CacheManager;
import com.codearena.codearenabackendmallservice.mapper.MallProductMapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import org.apache.commons.lang3.StringUtils;

@Service
public class ProductService extends ServiceImpl<MallProductMapper, MallProduct> {

    @Resource
    private JdbcTemplate db;

    @Resource
    private CacheManager cache;

    public long add(ProductAddRequest request) {
        throwIf(StringUtils.isBlank(request.getName()) || request.getName().length() > 128
                || request.getPrice() == null || request.getPrice() <= 0 || request.getStock() == null
                || request.getStock() < 0 || request.getCategoryId() == null, PARAMS_ERROR);
        throwIf(db.queryForObject("SELECT COUNT(*) FROM mall_category WHERE id=?", Integer.class,
                request.getCategoryId()) == 0, NOT_FOUND_ERROR);
        MallProduct product = new MallProduct();
        org.springframework.beans.BeanUtils.copyProperties(request, product);
        product.setOnSale(true);
        throwIf(!save(product), OPERATION_ERROR);
        return product.getId();
    }

    public boolean change(long id, boolean onSale, int restock) {
        throwIf(restock < 0, PARAMS_ERROR);
        int updated = db.update("UPDATE mall_product SET onSale=?,stock=stock+? WHERE id=?", onSale, restock, id);
        cache.invalidate("codearena:product:" + id);
        return updated == 1;
    }

    public MallProduct detail(long id) {
        MallProduct product = cache.get("codearena:product:" + id, MallProduct.class, () -> getById(id));
        throwIf(product == null || !product.getOnSale(), NOT_FOUND_ERROR);
        return product;
    }

    public Page<MallProduct> search(ProductQueryRequest query) {
        return search(query, true);
    }

    public Page<MallProduct> search(ProductQueryRequest query, Boolean onSale) {
        return lambdaQuery().eq(onSale != null, MallProduct::getOnSale, onSale)
                .eq(query.getCategoryId() != null, MallProduct::getCategoryId, query.getCategoryId())
                .like(StringUtils.isNotBlank(query.getName()), MallProduct::getName, query.getName())
                .orderByDesc(MallProduct::getId).page(PageUtils.getPage(query));
    }

    public long category(String name) {
        throwIf(StringUtils.isBlank(name) || name.length() > 80, PARAMS_ERROR);
        long id = IdWorker.getId();
        db.update("INSERT INTO mall_category(id,name) VALUES(?,?)", id, name);
        return id;
    }

    public List<Map<String, Object>> categories() {
        return db.queryForList("SELECT id,name FROM mall_category ORDER BY id");
    }

    public long address(long uid, AddressAddRequest request) {
        throwIf(StringUtils.isAnyBlank(request.getContact(), request.getPhone(), request.getAddress())
                || request.getContact().length() > 64 || request.getPhone().length() > 32
                || request.getAddress().length() > 320, PARAMS_ERROR);
        long id = IdWorker.getId();
        db.update("INSERT INTO mall_address(id,userId,contact,phone,address) VALUES(?,?,?,?,?)", id, uid,
                request.getContact(), request.getPhone(), request.getAddress());
        return id;
    }

    public List<Map<String, Object>> addresses(long uid) {
        return db.queryForList("SELECT * FROM mall_address WHERE userId=? ORDER BY id DESC", uid);
    }

    public boolean removeAddress(long uid, long id) {
        return db.update("DELETE FROM mall_address WHERE id=? AND userId=?", id, uid) == 1;
    }

    /** 数量设为零时移除，客户端提交目标数量便于重复请求。 */
    public boolean cart(long uid, long id, int quantity) {
        throwIf(quantity < 0 || quantity > 99, PARAMS_ERROR);
        if (quantity == 0) {
            db.update("DELETE FROM mall_cart WHERE userId=? AND productId=?", uid, id);
        } else {
            detail(id);
            db.update("INSERT INTO mall_cart(userId,productId,quantity) VALUES(?,?,?) ON DUPLICATE KEY UPDATE quantity=?",
                    uid, id, quantity, quantity);
        }
        return true;
    }

    public List<Map<String, Object>> carts(long uid) {
        return db.queryForList("SELECT p.*,c.quantity FROM mall_cart c JOIN mall_product p ON c.productId=p.id WHERE c.userId=?", uid);
    }

    public boolean clear(long uid) {
        db.update("DELETE FROM mall_cart WHERE userId=?", uid);
        return true;
    }
}
