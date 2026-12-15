package cn.net.hbl.ai.translation.converter;

import cn.net.hbl.ai.translation.enums.MembershipTypeEnum;
import jakarta.persistence.Converter;

@Converter(autoApply = false)
public class MembershipTypeEnumConverter extends EnumConverter<MembershipTypeEnum> {
    public MembershipTypeEnumConverter() {
        super(MembershipTypeEnum.class);
    }
}