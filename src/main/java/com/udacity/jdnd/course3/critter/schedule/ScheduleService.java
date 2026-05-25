package com.udacity.jdnd.course3.critter.schedule;

import com.udacity.jdnd.course3.critter.pet.Pet;
import com.udacity.jdnd.course3.critter.pet.PetRepository;
import com.udacity.jdnd.course3.critter.user.Customer;
import com.udacity.jdnd.course3.critter.user.CustomerRepository;
import com.udacity.jdnd.course3.critter.user.Employee;
import com.udacity.jdnd.course3.critter.user.EmployeeRepository;
import com.udacity.jdnd.course3.critter.user.EmployeeSkill;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

@Service
@Transactional
public class ScheduleService {

    @Autowired
    private ScheduleRepository scheduleRepository;

    @Autowired
    private EmployeeRepository employeeRepository;

    @Autowired
    private PetRepository petRepository;

    @Autowired
    private CustomerRepository customerRepository;

    public Schedule createSchedule(LocalDate date, Set<EmployeeSkill> activities,
                                   List<Long> employeeIds, List<Long> petIds) {
        Schedule schedule = new Schedule();
        schedule.setDate(date);
        schedule.setActivities(activities);
        if (employeeIds != null && !employeeIds.isEmpty()) {
            schedule.setEmployees(new ArrayList<>(employeeRepository.findAllById(employeeIds)));
        }
        if (petIds != null && !petIds.isEmpty()) {
            schedule.setPets(new ArrayList<>(petRepository.findAllById(petIds)));
        }
        return scheduleRepository.save(schedule);
    }

    public List<Schedule> getAllSchedules() {
        return scheduleRepository.findAll();
    }

    public List<Schedule> getScheduleForEmployee(Long employeeId) {
        Employee employee = employeeRepository.findById(employeeId)
                .orElseThrow(() -> new RuntimeException("Employee not found: " + employeeId));
        return scheduleRepository.findByEmployeesContains(employee);
    }

    public List<Schedule> getScheduleForPet(Long petId) {
        Pet pet = petRepository.findById(petId)
                .orElseThrow(() -> new RuntimeException("Pet not found: " + petId));
        return scheduleRepository.findByPetsContains(pet);
    }

    public List<Schedule> getScheduleForCustomer(Long customerId) {
        Customer customer = customerRepository.findById(customerId)
                .orElseThrow(() -> new RuntimeException("Customer not found: " + customerId));
        List<Pet> customerPets = petRepository.findByCustomer(customer);
        if (customerPets.isEmpty()) {
            return new ArrayList<>();
        }
        return scheduleRepository.findByPetsIn(customerPets);
    }
}
