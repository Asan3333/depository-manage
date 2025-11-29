package com.dreamchaser.depository_manage.service.impl;

import com.dreamchaser.depository_manage.entity.DepositoryRecord;
import com.dreamchaser.depository_manage.entity.Material;
import com.dreamchaser.depository_manage.entity.SimpleDepositoryRecord;
import com.dreamchaser.depository_manage.exception.MyException;
import com.dreamchaser.depository_manage.mapper.*;
import com.dreamchaser.depository_manage.pojo.DepositoryRecordP;
import com.dreamchaser.depository_manage.pojo.SimpleDepositoryRecordP;
import com.dreamchaser.depository_manage.service.DepositoryRecordService;
import com.dreamchaser.depository_manage.utils.ObjectFormatUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * @author Dreamchaser
 */
@Service
public class DepositoryRecordServiceImpl implements DepositoryRecordService {
    @Autowired
    private DepositoryRecordMapper depositoryRecordMapper;
    @Autowired
    private DepositoryMapper depositoryMapper;
    @Autowired
    private TransferRecordMapper transferRecordMapper;
    @Autowired
    private UserMapper userMapper;
    @Autowired
    private MaterialMapper materialMapper;
    @Override
    public Integer apply(Map<String, Object> map) {
        map.put("applyTime",new Date());
        boolean adminDirect = Boolean.TRUE.equals(map.get("adminDirect"));
        if (!adminDirect){
            map.put("state","待审核");
            return depositoryRecordMapper.insertDepositoryRecord(map);
        }
        // 管理员直通：创建记录后直接审核通过并验收
        map.put("state","待审核");
        depositoryRecordMapper.insertDepositoryRecord(map);
        Integer newId = ObjectFormatUtil.toInteger(map.get("id"));
        // 审核通过
        Map<String,Object> review = new HashMap<>();
        review.put("id", newId);
        review.put("reviewPass", 1);
        review.put("reviewRemark", "管理员直通审核");
        // 透传类型（可选）
        if (map.get("typeId") != null){ review.put("typeId", map.get("typeId")); }
        review(review, ObjectFormatUtil.toInteger(map.get("adminId")));
        // 验收通过
        Map<String,Object> check = new HashMap<>();
        check.put("id", newId);
        check.put("checkPass", 1);
        check.put("checkRemark", "管理员直通验收");
        // 透传类型（可选）
        if (map.get("typeId") != null){ check.put("typeId", map.get("typeId")); }
        return review(check, ObjectFormatUtil.toInteger(map.get("adminId")));
    }

    /**
     * 转移申请
     * @param map 仓库调度信息
     * @return
     */
    @Override
    @Transactional
    public Integer transferApply(Map<String, Object> map) {
        boolean adminDirect = Boolean.TRUE.equals(map.get("adminDirect"));
        map.put("state","待审核");
        map.put("type",0);
        map.put("depositoryId",map.get("fromId"));
        depositoryRecordMapper.insertDepositoryRecord(map);
        map.put("fromId",map.get("id"));
        //清除主键
        map.remove("id");
        map.put("depositoryId",map.get("toId"));
        map.put("type",1);
        depositoryRecordMapper.insertDepositoryRecord(map);
        map.put("toId",map.get("id"));
        //清除主键
        map.remove("id");
        Integer affected = transferRecordMapper.addTransferRecord(map);
        if (adminDirect){
            Integer adminId = ObjectFormatUtil.toInteger(map.get("adminId"));
            // 审核+验收 from 记录
            Map<String,Object> r1 = new HashMap<>();
            r1.put("id", ObjectFormatUtil.toInteger(map.get("fromId")));
            r1.put("reviewPass", 1);
            review(r1, adminId);
            Map<String,Object> c1 = new HashMap<>();
            c1.put("id", ObjectFormatUtil.toInteger(map.get("fromId")));
            c1.put("checkPass", 1);
            review(c1, adminId);
            // 审核+验收 to 记录
            Map<String,Object> r2 = new HashMap<>();
            r2.put("id", ObjectFormatUtil.toInteger(map.get("toId")));
            r2.put("reviewPass", 1);
            review(r2, adminId);
            Map<String,Object> c2 = new HashMap<>();
            c2.put("id", ObjectFormatUtil.toInteger(map.get("toId")));
            c2.put("checkPass", 1);
            review(c2, adminId);
        }
        return affected;
    }

    @Override
    @Transactional
    public Integer review(Map<String, Object> map,Integer userid) {
        if (map.containsKey("reviewPass")){
            map.put("reviewTime",new Date());
            map.put("reviewerId",userid);
            Integer reviewPass= (Integer) map.get("reviewPass");
            if (reviewPass==1){
                map.put("state","待验收");
            }else {
                map.put("state","审核未通过");
            }
        }else {
            map.put("checkTime",new Date());
            map.put("checkerId",userid);
            DepositoryRecord record=depositoryRecordMapper.findDepositoryRecordById(ObjectFormatUtil.toInteger(map.get("id")));
            map.put("depositoryId",record.getDepositoryId());
            map.put("mname",record.getMname());
            List<Material> list=materialMapper.findMaterialByCondition(map);

            Integer checkPass= (Integer) map.get("checkPass");
            if (checkPass==1){
                if (1 == record.getType()){
                    // 入库：若不存在对应物料，创建；存在则仅增加数量，并以本次单价更新（或保留原单价）
                    map.put("state","已入库");
                    if (list == null || list.isEmpty()) {
                        Map<String,Object> insert = new HashMap<>(6);
                        insert.put("depositoryId", record.getDepositoryId());
                        insert.put("mname", record.getMname());
                        insert.put("quantity", record.getQuantity());
                        // 价格字段按“单个金额”口径存储为单价
                        insert.put("price", record.getPrice());
                        // 若前端已明确提供类型，则优先使用
                        Integer incomingType = map.get("typeId")!=null ? ObjectFormatUtil.toInteger(map.get("typeId")) : null;
                        if (incomingType != null){
                            insert.put("typeId", incomingType);
                        } else {
                        Map<String,Object> probe = new HashMap<>(1);
                        probe.put("mname", record.getMname());
                        List<Material> likeList = materialMapper.findMaterialByCondition(probe);
                        if (likeList != null && !likeList.isEmpty()) {
                            Integer typeId = likeList.get(0).getTypeId();
                            if (typeId != null) {
                                insert.put("typeId", typeId);
                                }
                            }
                        }
                        materialMapper.insertMaterial(insert);
                    } else {
                        Material material=list.get(0);
                        Double curQty = material.getQuantity()==null?0.0:material.getQuantity();
                        Double addQty = record.getQuantity()==null?0.0:record.getQuantity();
                        material.setQuantity(curQty + addQty);
                        // 将单价更新为本次单价（若传入）
                        if (record.getPrice()!=null){
                            material.setPrice(record.getPrice());
                        }
                        // 可选：若传入了类型且与现有不一致，则更新
                        Integer newType = map.get("typeId")!=null ? ObjectFormatUtil.toInteger(map.get("typeId")) : null;
                        if (newType != null){
                            if (material.getTypeId() == null || !material.getTypeId().equals(newType)){
                                material.setTypeId(newType);
                            }
                        }
                        materialMapper.updateMaterial(material);
                    }
                }else {
                    // 出库：必须存在库存
                    if (list == null || list.isEmpty()) {
                        throw new MyException("库存中不存在该物料，无法出库");
                    }
                    Material material=list.get(0);
                    Double matQty = material.getQuantity()==null?0.0:material.getQuantity();
                    Double unit = material.getPrice()==null?0.0:material.getPrice(); // 单价（单个金额）
                    Double outQty = record.getQuantity()==null?0.0:record.getQuantity();
                    if (matQty < outQty){
                        throw new MyException("库存不足于该出库请求");
                    }
                    // 出库总金额 = 单价 * 数量，保留两位
                    double outAmount = new java.math.BigDecimal(unit)
                            .multiply(new java.math.BigDecimal(outQty))
                            .setScale(2, java.math.RoundingMode.HALF_UP)
                            .doubleValue();
                    // 更新库存数量（单价不变）
                    if (matQty.equals(outQty)){
                        materialMapper.deleteMaterialById(material.getId());
                    }else {
                        material.setQuantity(matQty - outQty);
                        materialMapper.updateMaterial(material);
                    }
                    // 状态与记录金额
                    map.put("state","已出库");
                    // 记录价格字段为“单个金额（单价）”，若前端未传则用当前库存单价
                    if (map.get("price") == null){
                        map.put("price", unit);
                    }
                }
            }else {
                map.put("state","验收未通过");
            }
        }
        return depositoryRecordMapper.updateDepositoryRecord(map);
    }


    @Override
    public Integer updateDepositoryRecord(Map<String, Object> map) {
        return depositoryRecordMapper.updateDepositoryRecord(map);
    }

    @Override
    public DepositoryRecordP findDepositoryRecordById(Integer id) {
        return singlePack(depositoryRecordMapper.findDepositoryRecordById(id));
    }

    public Integer checkPass(){
        return null;
    }

    @Override
    public List<DepositoryRecord> findDepositoryRecordAll() {
        return depositoryRecordMapper.findDepositoryRecordAll();
    }

    @Override
    public List<DepositoryRecordP> findDepositoryRecordPByCondition(Map<String,Object> map) {
        Integer size = 8,page=1;
        if (map.containsKey("size")){
            size=ObjectFormatUtil.toInteger(map.get("size"));
            map.put("size", size);
        }
        if (map.containsKey("page")){
            page=ObjectFormatUtil.toInteger(map.get("page"));
            map.put("begin",(page-1)*size);
        }
        return pack(depositoryRecordMapper.findDepositoryRecordByCondition(map));
    }

    @Override
    public List<SimpleDepositoryRecordP> findMyTask(Map<String, Object> map) {
        Integer size = 10,page=1;
        if (map.containsKey("size")){
            size=ObjectFormatUtil.toInteger(map.get("size"));
            map.put("size", size);
        }
        if (map.containsKey("page")){
            page=ObjectFormatUtil.toInteger(map.get("page"));
            map.put("begin",(page-1)*size);
        }
        return simplePack(depositoryRecordMapper.findMyTask(map));
    }

    @Override
    public Integer deleteDepositoryRecordById(Integer id) {
        return depositoryRecordMapper.deleteDepositoryRecordById(id);
    }

    @Override
    public Integer deleteDepositoryRecordByIds(List<Integer> list) {
        return depositoryRecordMapper.deleteDepositoryRecordByIds(list);
    }

    @Override
    public Integer findCount() {
        return depositoryRecordMapper.findCount();
    }

    @Override
    public Integer findMyTaskCount(Map<String,Object> map) {
        return depositoryRecordMapper.findMyTaskCount(map);
    }

    @Override
    public Integer findCountByCondition(Map<String, Object> map) {
        return depositoryRecordMapper.findCountByCondition(map);
    }

    /**
     * 对查出来的记录进行包装，包装成前端需要的数据
     * @param list SimpleDepositoryRecord集合
     * @return 包装好的集合
     */
    private List<SimpleDepositoryRecordP> simplePack(List<SimpleDepositoryRecord> list){
        List<SimpleDepositoryRecordP> result=new ArrayList<>(list.size());
        for (SimpleDepositoryRecord record: list){
            SimpleDepositoryRecordP d=new SimpleDepositoryRecordP(record);
            d.setApplicantName(userMapper.findUserNameById(record.getApplicantId()));
            result.add(d);
        }
        return result;
    }
    /**
     * 对查出来的记录进行包装，包装成前端需要的数据
     * @param list DepositoryRecord集合
     * @return 包装好的集合
     */
    private List<DepositoryRecordP> pack(List<DepositoryRecord> list){
        List<DepositoryRecordP> result=new ArrayList<>(list.size());
        for (DepositoryRecord record: list){
            result.add(singlePack(record));
        }
        return result;
    }
    private DepositoryRecordP singlePack(DepositoryRecord record){
        DepositoryRecordP d=new DepositoryRecordP(record);
        d.setApplicantName(userMapper.findUserNameById(record.getApplicantId()));
        d.setDepositoryName(depositoryMapper.findDepositoryNameById(record.getDepositoryId()));
        if (record.getReviewerId()!=null){
            d.setReviewerName(userMapper.findUserNameById(record.getReviewerId()));
        }
        if (record.getCheckerId()!=null){
            d.setCheckerName(userMapper.findUserNameById(record.getCheckerId()));
        }
        return d;
    }

}
