package com.bigcompany.empanalytics;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.file.Path;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
public class EmployeeManagerTests {

    private EmployeeManager employeeManager = new EmployeeManager();

    @BeforeAll
    void setup() throws IOException {
        Path csvPath = Path.of("src/test/java/com/bigcompany/empanalytics/resources/employees1.csv");
        employeeManager.loadEmployees(csvPath);
    }

    @Test
    public void verifyUnderpaidManagers() throws IOException {        

        var underPaidManagers = employeeManager.getUnderpaidManagers();
        assertTrue(underPaidManagers.containsKey(124), "Manager 124 should be underpaid");
        assertTrue(underPaidManagers.get(124) == 15000.0, "Manager 124 underpayment should be 15000.0");
    }

    @Test
    public void verifyOverpaidManagers() throws IOException {

        var overpaidManagers = employeeManager.getOverpaidManagers();

        assertTrue(overpaidManagers.containsKey(123), "Manager 123 should be overpaid");
        assertTrue(overpaidManagers.get(123) == 27375.0, "Manager 123 overpayment should be 27375.0");

    }

    @Test
    public void verifyEmployeesWithLongManagerialChains() throws IOException {

        var longChainEmployees = employeeManager.getEmployeesWithLongManagerialChains(4);

        assertTrue(longChainEmployees.stream().anyMatch(x -> x.getId() == 610), "Employee 610 has long mangerical chain");
    }

    @Test
    public void verifyLoadCountAndCeo() {
        var all = employeeManager.getEmployees();
        // Expecting 61 employees based on test CSV
        assertEquals(61, all.size(), "Should load 61 employees from CSV");

        // CEO should be present and have null managerId
        assertTrue(all.stream().anyMatch(e -> e.getId() == 123 && e.getManagerId() == null), "CEO 123 should exist with no manager");
    }

    @Test
    public void verifyManagerMapContents() {
        var managerMap = employeeManager.getManagerToEmployeesMap();

        // Manager 301 should exist and have exactly 2 direct reports: 401 and 402
        var mgr301 = managerMap.keySet().stream().filter(m -> m.getId() == 301).findFirst();
        assertTrue(mgr301.isPresent(), "Manager 301 should be present in manager map");
        var subs = managerMap.get(mgr301.get());
        assertNotNull(subs);
        assertEquals(2, subs.size(), "Manager 301 should have 2 direct reports");
        assertTrue(subs.stream().anyMatch(s -> s.getId() == 401));
        assertTrue(subs.stream().anyMatch(s -> s.getId() == 402));
    }

    @Test
    public void verifyLongChainThresholds() {
        // For threshold 4, level-5 employees (e.g., 501) should be returned
        var chain4 = employeeManager.getEmployeesWithLongManagerialChains(4);
        assertTrue(chain4.stream().anyMatch(e -> e.getId() == 501), "Employee 501 should be in chain>4 results");
        assertTrue(chain4.stream().anyMatch(e -> e.getId() == 610), "Employee 610 should be in chain>4 results");

        // For threshold 5, level-5 employees should NOT be returned, but level-6 should
        var chain5 = employeeManager.getEmployeesWithLongManagerialChains(5);
        assertFalse(chain5.stream().anyMatch(e -> e.getId() == 501), "Employee 501 should NOT be in chain>5 results");
        assertTrue(chain5.stream().anyMatch(e -> e.getId() == 610), "Employee 610 should be in chain>5 results");
    }



}
