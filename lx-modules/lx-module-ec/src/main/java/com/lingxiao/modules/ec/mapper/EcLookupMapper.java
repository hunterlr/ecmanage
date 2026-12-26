package com.lingxiao.modules.ec.mapper;

import com.lingxiao.modules.ec.dto.EcOption;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 电商模块对基础表的只读查询。
 *
 * <p>不跨模块引用 system 的实体 / Mapper，只按表名读 {@code sys_user} 与字典表。</p>
 */
@Mapper
public interface EcLookupMapper {

    /** 责任人候选：所有启用的后台用户。 */
    @Select("SELECT user_id AS id, COALESCE(nickname, username) AS label, username AS sub "
            + "FROM sys_user WHERE del_flag = '0' AND status = '0' ORDER BY user_id")
    List<EcOption> selectEnabledUsers();

    /** 全部未删除的用户「ID → 昵称」；责任人停用后仍能显示名字。 */
    @Select("SELECT user_id AS id, COALESCE(nickname, username) AS label FROM sys_user "
            + "WHERE del_flag = '0' ORDER BY user_id")
    List<EcOption> selectAllUsers();

    /** 字典值 → 标签，Excel 导入导出用。 */
    @Select("SELECT dict_value AS code, dict_label AS label FROM sys_dict_data "
            + "WHERE dict_type = #{dictType} AND status = '0' AND del_flag = '0' ORDER BY dict_sort")
    List<EcOption> selectDict(@Param("dictType") String dictType);
}
