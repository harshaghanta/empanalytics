package com.bigcompany.empanalytics;

import lombok.AllArgsConstructor;
import lombok.Getter;

@AllArgsConstructor
@Getter
public class Employee {

    private int id;
    private String firstName;
    private String lastName;
    private double salaray;
    private Integer managerId;
}
