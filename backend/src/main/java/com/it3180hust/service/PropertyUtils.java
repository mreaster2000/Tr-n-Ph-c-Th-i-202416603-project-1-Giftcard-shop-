package com.it3180hust.service;

import java.beans.PropertyDescriptor;
import java.util.HashSet;
import java.util.Set;

import org.springframework.beans.BeanWrapper;
import org.springframework.beans.BeanWrapperImpl;

public class PropertyUtils {
    // Collect null fields and protected Hibernate/entity properties to skip during partial updates
    public static String[] getIgnoredPropertyNames(Object source){
        final BeanWrapper src = new BeanWrapperImpl(source);
        PropertyDescriptor[] pds = src.getPropertyDescriptors();

        Set<String> emptyNames = new HashSet<>();
        for (PropertyDescriptor pd : pds){
            if (src.getPropertyValue(pd.getName()) == null){
                emptyNames.add(pd.getName());
            }
        }

        emptyNames.add("id");
        emptyNames.add("version");
        emptyNames.add("reviews");
        emptyNames.add("ratings");
        emptyNames.add("skus");
        emptyNames.add("createdAt");

        return emptyNames.toArray(new String[0]);
    }
}
