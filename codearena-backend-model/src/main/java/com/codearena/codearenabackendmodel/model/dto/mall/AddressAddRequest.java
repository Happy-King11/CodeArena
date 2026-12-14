package com.codearena.codearenabackendmodel.model.dto.mall;

import lombok.Data;
import java.io.Serializable;

@Data
public class AddressAddRequest implements Serializable {

    private String contact;

    private String phone;

    private String address;

    private static final long serialVersionUID = 1L;
}
