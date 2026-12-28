package com.wongsakronDBD.ChangeRequest.domain.dtos;

import lombok.Getter;
import lombok.Setter;

import java.util.UUID;

@Getter
@Setter
public class SystemsOwnResponseDto {
    private UUID systemId;
    private String name;
    private String description;
    private String systemOwnerName;
    private String serviceOwnerName;
    private Boolean inScope;
}
