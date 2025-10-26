package com.bigcompany.empanalytics;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;

import lombok.extern.slf4j.Slf4j;

@Service
@Slf4j
public class EmployeeManager {

    // In-memory collection of loaded employees.
    private final List<Employee> employees = new ArrayList<>();

    /**
     * Load employees from a CSV file.
     * Columns (id, firstName, lastName, salary, managerId)
     *
     * @param csvPath path to CSV file
     * @throws IOException when file can't be read
     */
    public void loadEmployees(Path csvPath) throws IOException {
        if (csvPath == null) {
            throw new IllegalArgumentException("csvPath must not be null");        }

        
        try (BufferedReader reader = Files.newBufferedReader(csvPath)) {
            String line;
            boolean headerLine = true;
            while ((line = reader.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty()) {
                    continue;
                }

                // -1 to include trailing empty strings
                String[] parts = line.split(",", -1);
                if (headerLine) {
                    headerLine = false;
                    if (parts.length > 0) {

                        if (!parts[0].trim().matches("^\\d+$")) {
                            log.debug("Skip header line: {}", line);
                            continue;
                        }
                    }
                }

                if (parts.length < 4) {
                    log.warn("csv format mismatch : {}", line);
                    continue;
                }

                try {
                    int id = Integer.parseInt(parts[0].trim());
                    String firstName = parts[1].trim();
                    String lastName = parts[2].trim();
                    double salary = Double.parseDouble(parts[3].trim());
                    Integer managerId = null;
                    String strManId = parts[4].trim();
                    if (!strManId.isEmpty()) {
                        managerId = Integer.valueOf(strManId);
                    }

                    Employee e = new Employee(id, firstName, lastName, salary, managerId);
                    employees.add(e);
                } catch (NumberFormatException nfe) {
                    log.warn("skipping line due to number parse error: {} ", line);
                }
            }
        }
       

        log.info("Loaded {} employees from {}", employees.size(), csvPath);
    }

    /**
     * Return an unmodifiable view of loaded employees.
     */
    public List<Employee> getEmployees() {
        return Collections.unmodifiableList(new ArrayList<>(employees));

    }

    /**
     * Creates a map of managers to their direct reports.
     * @return Map where each manager is mapped to their list of direct reports
     */
    public Map<Employee, List<Employee>> getManagerToEmployeesMap() {
        Map<Employee, List<Employee>> managerMap = new HashMap<>();
        
        Map<Integer, Employee> empIdMap = employees.stream()
                .collect(Collectors.toMap(Employee::getId, emp -> emp));
        
        // Group employees by their manager
        for (Employee employee : employees) {
            Integer managerId = employee.getManagerId();
            if (managerId != null) {
                Employee manager = empIdMap.get(managerId);
                if (manager != null) {
                    managerMap.computeIfAbsent(manager, k -> new ArrayList<>()).add(employee);
                }
            }
        }
        
        // Return unmodifiable view
        Map<Employee, List<Employee>> result = new HashMap<>();
        for (Map.Entry<Employee, List<Employee>> entry : managerMap.entrySet()) {
            result.put(entry.getKey(), Collections.unmodifiableList(entry.getValue()));
        }
        
        return Collections.unmodifiableMap(result);
    }

    // Find managers earning at least 20% more than the average salary of its direct subordinates,
    /**
     * Returns a Map of ManagerId and the offset amount with which they are far off from the min salary
     * @return
     */
    public Map<Integer, Double> getUnderpaidManagers() {
        Map<Integer, Double> underpaidManagers = new HashMap<>();

        Map<Employee, List<Employee>> managerMap = getManagerToEmployeesMap();

        for (Map.Entry<Employee, List<Employee>> entry : managerMap.entrySet()) {
            Employee manager = entry.getKey();
            List<Employee> subordinates = entry.getValue();

            double avgSubordinateSalary = getAvgSubordinateSalary(subordinates);

            double expectedManagerSalary = avgSubordinateSalary * 1.2;

            if (manager.getSalaray() < expectedManagerSalary) {
                underpaidManagers.put(manager.getId(), expectedManagerSalary - manager.getSalaray());
            }
        }

        return underpaidManagers;
    }

    // Find managers earning 50% more than the average salary of its direct subordinates,
    /**
     * Returns a Map of ManagerId and the excess offset amount they are paid
     * @return
     */
    public Map<Integer, Double> getOverpaidManagers() {
        Map<Integer, Double> overpaidManagers = new HashMap<>();

        Map<Employee, List<Employee>> managerMap = getManagerToEmployeesMap();

        for (Map.Entry<Employee, List<Employee>> entry : managerMap.entrySet()) {
            Employee manager = entry.getKey();
            List<Employee> subordinates = entry.getValue();

            double avgSubordinateSalary = getAvgSubordinateSalary(subordinates);

            double expectedManagerSalary = avgSubordinateSalary * 1.5;

            if (manager.getSalaray() > expectedManagerSalary) {
                overpaidManagers.put(manager.getId(), manager.getSalaray() - expectedManagerSalary);
            }
        }

        return overpaidManagers;
    }

    // Find Employees who have more than specified number of managers between them and the CEO
    /**
     * Returns list of employees who have more than the specified number of managers between them and the CEO
     * @param reportingChainLength 
     * @return
     */
    public List<Employee> getEmployeesWithLongManagerialChains(int reportingChainLength) {
        Map<Employee, List<Employee>> managerMap = getManagerToEmployeesMap();
        List<Employee> result = new ArrayList<>();
        
        // Find the single CEO - employee with no manager
        Employee ceo = employees.stream()
                .filter(emp -> emp.getManagerId() == null)
                .findFirst()
                .orElse(null);
        
        if (ceo == null) {
            return result; // No CEO found, return empty list
        }
        
        // Traverse down from CEO using DFS to track depth
        traverseAndCollectByDepth(ceo, managerMap, 0, reportingChainLength, result);
        
        return result;
    }


    /// Traverses the managerial hierarchy to find employees with long chains.
    /**
     * Recursively traverses the managerial hierarchy to find employees exceeding target depth.
     * @param manager
     * @param managerMap
     * @param currentDepth
     * @param targetDepth
     * @param result
     */
    private void traverseAndCollectByDepth(Employee manager, Map<Employee, List<Employee>> managerMap,
                                         int currentDepth, int targetDepth, List<Employee> result) {
        // If current depth exceeds target, add to result
        if (currentDepth > targetDepth) {
            result.add(manager);
        }
        
        // Recursively traverse subordinates
        List<Employee> subordinates = managerMap.get(manager);
        if (subordinates != null) {
            for (Employee subordinate : subordinates) {
                traverseAndCollectByDepth(subordinate, managerMap, currentDepth + 1, targetDepth, result);
            }
        }
    }

    private double getAvgSubordinateSalary(List<Employee> subordinates) {
        double avgSubordinateSalary = subordinates.stream()
                .mapToDouble(Employee::getSalaray)
                .average()
                .orElse(0.0);
        return avgSubordinateSalary;
    }


}
