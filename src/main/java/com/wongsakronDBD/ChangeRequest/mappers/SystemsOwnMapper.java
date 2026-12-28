package com.wongsakronDBD.ChangeRequest.mappers;

import com.wongsakronDBD.ChangeRequest.domain.dtos.SystemsOwnResponseDto;
import com.wongsakronDBD.ChangeRequest.domain.entities.SystemsOwn;
import org.springframework.stereotype.Component;

@Component
public class SystemsOwnMapper {

  public SystemsOwnResponseDto toDto(SystemsOwn entity){
      SystemsOwnResponseDto dto = new SystemsOwnResponseDto();
      dto.setSystemId(entity.getSystemId());
      dto.setName(entity.getName());
      dto.setDescription(entity.getDescription());
      if(entity.getSystemOwn() != null){
          dto.setSystemOwnerName(entity.getSystemOwn().getFullName());
      }
      if(entity.getServiceOwn() != null) {
          dto.setServiceOwnerName(entity.getServiceOwn().getFullName());
      }
      dto.setInScope(entity.getInScope());

      return dto;
  }
}
