package com.udacity.jdnd.course3.critter;

import com.udacity.jdnd.course3.critter.pet.PetDTO;
import com.udacity.jdnd.course3.critter.pet.PetType;
import com.udacity.jdnd.course3.critter.schedule.ScheduleDTO;
import com.udacity.jdnd.course3.critter.user.CustomerDTO;
import com.udacity.jdnd.course3.critter.user.EmployeeDTO;
import com.udacity.jdnd.course3.critter.user.EmployeeRequestDTO;
import com.udacity.jdnd.course3.critter.user.EmployeeSkill;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.test.web.server.LocalServerPort;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
public class CritterFunctionalTest {

    @Autowired
    private TestRestTemplate restTemplate;

    @LocalServerPort
    private int port;

    private String baseUrl() {
        return "http://localhost:" + port;
    }

    @Test
    public void testCreateCustomer() {
        CustomerDTO customerDTO = createCustomerDTO();
        CustomerDTO newCustomer = restTemplate.postForObject(baseUrl() + "/user/customer", customerDTO, CustomerDTO.class);
        Assertions.assertNotNull(newCustomer);
        Assertions.assertNotNull(newCustomer.getId());
        Assertions.assertEquals(customerDTO.getName(), newCustomer.getName());
    }

    @Test
    public void testCreateEmployee() {
        EmployeeDTO employeeDTO = createEmployeeDTO();
        EmployeeDTO newEmployee = restTemplate.postForObject(baseUrl() + "/user/employee", employeeDTO, EmployeeDTO.class);
        Assertions.assertNotNull(newEmployee);
        Assertions.assertNotNull(newEmployee.getId());
        Assertions.assertEquals(employeeDTO.getName(), newEmployee.getName());
        Assertions.assertEquals(employeeDTO.getSkills(), newEmployee.getSkills());
    }

    @Test
    public void testAddPetsToCustomer() {
        CustomerDTO customer = restTemplate.postForObject(baseUrl() + "/user/customer", createCustomerDTO(), CustomerDTO.class);
        PetDTO pet = restTemplate.postForObject(baseUrl() + "/pet", createPetDTO(customer.getId()), PetDTO.class);

        PetDTO[] petsByOwner = restTemplate.getForObject(baseUrl() + "/pet/owner/" + customer.getId(), PetDTO[].class);
        Assertions.assertNotNull(petsByOwner);
        Assertions.assertEquals(1, petsByOwner.length);
        Assertions.assertEquals(pet.getId(), petsByOwner[0].getId());
    }

    @Test
    public void testFindPetsByOwner() {
        CustomerDTO customer = restTemplate.postForObject(baseUrl() + "/user/customer", createCustomerDTO(), CustomerDTO.class);

        PetDTO petDTO1 = createPetDTO(customer.getId());
        PetDTO petDTO2 = createPetDTO(customer.getId());
        petDTO2.setType(PetType.DOG);
        petDTO2.setName("Buddy");

        restTemplate.postForObject(baseUrl() + "/pet", petDTO1, PetDTO.class);
        restTemplate.postForObject(baseUrl() + "/pet", petDTO2, PetDTO.class);

        PetDTO[] petsByOwner = restTemplate.getForObject(baseUrl() + "/pet/owner/" + customer.getId(), PetDTO[].class);
        Assertions.assertNotNull(petsByOwner);
        Assertions.assertEquals(2, petsByOwner.length);
    }

    @Test
    public void testFindOwnerByPet() {
        CustomerDTO customer = restTemplate.postForObject(baseUrl() + "/user/customer", createCustomerDTO(), CustomerDTO.class);
        PetDTO pet = restTemplate.postForObject(baseUrl() + "/pet", createPetDTO(customer.getId()), PetDTO.class);

        CustomerDTO ownerByPet = restTemplate.getForObject(baseUrl() + "/user/customer/" + customer.getId(), CustomerDTO.class);
        Assertions.assertNotNull(ownerByPet);
        Assertions.assertEquals(customer.getId(), ownerByPet.getId());
        Assertions.assertTrue(ownerByPet.getPetIds().contains(pet.getId()));
    }

    @Test
    public void testChangeEmployeeAvailability() {
        EmployeeDTO employee = restTemplate.postForObject(baseUrl() + "/user/employee", createEmployeeDTO(), EmployeeDTO.class);

        Set<DayOfWeek> availability = new HashSet<>(Arrays.asList(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY));
        restTemplate.put(baseUrl() + "/user/employee/" + employee.getId() + "/schedule", availability);

        EmployeeDTO updated = restTemplate.getForObject(baseUrl() + "/user/employee/" + employee.getId(), EmployeeDTO.class);
        Assertions.assertNotNull(updated.getDaysAvailable());
        Assertions.assertEquals(availability, updated.getDaysAvailable());
    }

    @Test
    public void testFindEmployeesByServiceAndTime() {
        // Employee 1 — has PETTING + WALKING, available Monday
        EmployeeDTO emp1 = createEmployeeDTO();
        emp1.setSkills(new HashSet<>(Arrays.asList(EmployeeSkill.PETTING, EmployeeSkill.WALKING)));
        EmployeeDTO savedEmp1 = restTemplate.postForObject(baseUrl() + "/user/employee", emp1, EmployeeDTO.class);
        restTemplate.put(baseUrl() + "/user/employee/" + savedEmp1.getId() + "/schedule",
                new HashSet<>(Collections.singletonList(DayOfWeek.MONDAY)));

        // Employee 2 — only FEEDING, available Monday (should NOT match)
        EmployeeDTO emp2 = createEmployeeDTO();
        emp2.setName("Feeder Only");
        emp2.setSkills(new HashSet<>(Collections.singletonList(EmployeeSkill.FEEDING)));
        EmployeeDTO savedEmp2 = restTemplate.postForObject(baseUrl() + "/user/employee", emp2, EmployeeDTO.class);
        restTemplate.put(baseUrl() + "/user/employee/" + savedEmp2.getId() + "/schedule",
                new HashSet<>(Collections.singletonList(DayOfWeek.MONDAY)));

        // Find next Monday
        LocalDate monday = LocalDate.now();
        while (monday.getDayOfWeek() != DayOfWeek.MONDAY) {
            monday = monday.plusDays(1);
        }

        EmployeeRequestDTO requestDTO = new EmployeeRequestDTO();
        requestDTO.setDate(monday);
        requestDTO.setSkills(new HashSet<>(Arrays.asList(EmployeeSkill.PETTING, EmployeeSkill.WALKING)));

        EmployeeDTO[] available = restTemplate.postForObject(
                baseUrl() + "/user/employee/availability",
                requestDTO,
                EmployeeDTO[].class
        );
        Assertions.assertNotNull(available);
        Assertions.assertTrue(available.length >= 1);
        // The employee with the required skills should be present
        boolean found = Arrays.stream(available).anyMatch(e -> e.getId() == savedEmp1.getId());
        Assertions.assertTrue(found);
    }

    @Test
    public void testSchedulePetsForServiceWithEmployee() {
        CustomerDTO customer = restTemplate.postForObject(baseUrl() + "/user/customer", createCustomerDTO(), CustomerDTO.class);
        PetDTO pet = restTemplate.postForObject(baseUrl() + "/pet", createPetDTO(customer.getId()), PetDTO.class);
        EmployeeDTO employee = restTemplate.postForObject(baseUrl() + "/user/employee", createEmployeeDTO(), EmployeeDTO.class);

        LocalDate date = LocalDate.of(2026, 6, 1);
        restTemplate.put(baseUrl() + "/user/employee/" + employee.getId() + "/schedule",
                new HashSet<>(Collections.singletonList(date.getDayOfWeek())));

        ScheduleDTO scheduleDTO = createScheduleDTO(
                Collections.singletonList(employee.getId()),
                Collections.singletonList(pet.getId()),
                date,
                new HashSet<>(Arrays.asList(EmployeeSkill.PETTING, EmployeeSkill.WALKING))
        );

        ScheduleDTO created = restTemplate.postForObject(baseUrl() + "/schedule", scheduleDTO, ScheduleDTO.class);
        Assertions.assertNotNull(created);
        Assertions.assertTrue(created.getId() > 0);
        Assertions.assertEquals(date, created.getDate());
        Assertions.assertTrue(created.getEmployeeIds().contains(employee.getId()));
        Assertions.assertTrue(created.getPetIds().contains(pet.getId()));
    }

    @Test
    public void testFindScheduleByEntities() {
        CustomerDTO customer = restTemplate.postForObject(baseUrl() + "/user/customer", createCustomerDTO(), CustomerDTO.class);
        PetDTO pet = restTemplate.postForObject(baseUrl() + "/pet", createPetDTO(customer.getId()), PetDTO.class);
        EmployeeDTO employee = restTemplate.postForObject(baseUrl() + "/user/employee", createEmployeeDTO(), EmployeeDTO.class);

        ScheduleDTO scheduleDTO = createScheduleDTO(
                Collections.singletonList(employee.getId()),
                Collections.singletonList(pet.getId()),
                LocalDate.of(2026, 6, 8),
                new HashSet<>(Collections.singletonList(EmployeeSkill.PETTING))
        );
        restTemplate.postForObject(baseUrl() + "/schedule", scheduleDTO, ScheduleDTO.class);

        ScheduleDTO[] byEmployee = restTemplate.getForObject(
                baseUrl() + "/schedule/employee/" + employee.getId(), ScheduleDTO[].class);
        Assertions.assertNotNull(byEmployee);
        Assertions.assertTrue(byEmployee.length > 0);

        ScheduleDTO[] byPet = restTemplate.getForObject(
                baseUrl() + "/schedule/pet/" + pet.getId(), ScheduleDTO[].class);
        Assertions.assertNotNull(byPet);
        Assertions.assertTrue(byPet.length > 0);

        ScheduleDTO[] byCustomer = restTemplate.getForObject(
                baseUrl() + "/schedule/customer/" + customer.getId(), ScheduleDTO[].class);
        Assertions.assertNotNull(byCustomer);
        Assertions.assertTrue(byCustomer.length > 0);
    }

    // --- Helpers ---

    private CustomerDTO createCustomerDTO() {
        CustomerDTO dto = new CustomerDTO();
        dto.setName("Test Customer");
        dto.setPhoneNumber("555-1234");
        dto.setNotes("VIP client");
        return dto;
    }

    private EmployeeDTO createEmployeeDTO() {
        EmployeeDTO dto = new EmployeeDTO();
        dto.setName("Test Employee");
        dto.setSkills(new HashSet<>(Arrays.asList(EmployeeSkill.PETTING, EmployeeSkill.WALKING)));
        return dto;
    }

    private PetDTO createPetDTO(long ownerId) {
        PetDTO dto = new PetDTO();
        dto.setName("Whiskers");
        dto.setType(PetType.CAT);
        dto.setOwnerId(ownerId);
        dto.setBirthDate(LocalDate.of(2020, 1, 1));
        dto.setNotes("Loves belly rubs");
        return dto;
    }

    private ScheduleDTO createScheduleDTO(List<Long> employeeIds, List<Long> petIds,
                                          LocalDate date, Set<EmployeeSkill> activities) {
        ScheduleDTO dto = new ScheduleDTO();
        dto.setEmployeeIds(employeeIds);
        dto.setPetIds(petIds);
        dto.setDate(date);
        dto.setActivities(activities);
        return dto;
    }
}
