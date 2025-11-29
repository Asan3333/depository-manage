package com.dreamchaser.depository_manage.service.impl;

import com.dreamchaser.depository_manage.entity.MaterialType;
import com.dreamchaser.depository_manage.mapper.MaterialTypeMapper;
import com.dreamchaser.depository_manage.service.MaterialTypeService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * @author 金昊霖
 */
@Service
public class MaterialTypeServiceImpl implements MaterialTypeService {
    @Autowired
    MaterialTypeMapper materialTypeMapper;
    @Override
    public Integer insertMaterialType(Map<String,Object> map) {
        return materialTypeMapper.insertMaterialType(map);
    }

    @Override
    public Integer updateMaterialType(Map<String, Object> map) {
        return materialTypeMapper.updateMaterialType(map);
    }

    @Override
    public Integer deleteMaterialTypeById(int id) {
        return materialTypeMapper.deleteMaterialTypeById(id);
    }

    @Override
    public List<Map<String, Object>> findByCondition(Map<String, Object> map) {
        List<MaterialType> list = materialTypeMapper.findMaterialTypeByCondition(map);
        List<Map<String,Object>> res = new ArrayList<>();
        for (MaterialType mt : list){
            Map<String,Object> row = new HashMap<>();
            row.put("id", mt.getId());
            row.put("tname", mt.getTname());
            row.put("introduce", mt.getIntroduce());
            res.add(row);
        }
        return res;
    }
}
