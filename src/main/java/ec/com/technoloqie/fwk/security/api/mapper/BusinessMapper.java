package ec.com.technoloqie.fwk.security.api.mapper;

import ec.com.technoloqie.fwk.security.api.dto.BusinessDto;
import ec.com.technoloqie.fwk.security.api.entity.Business;

public class BusinessMapper {
	
	private BusinessMapper() {}
	
	public static Business mapToBusiness(BusinessDto businessDto) {
		return new Business(
				businessDto.getId(),
				businessDto.getName()
				);
	}
	
	public static BusinessDto mapToBusinessDto(Business business) {
		return new BusinessDto(
				business.getId(),
				business.getName()
				);
	}

}
