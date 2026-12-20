package com.library.service;

import com.library.exception.DuplicateEntityException;
import com.library.exception.EntityNotFoundException;
import com.library.model.Branch;
import com.library.repository.Repository;
import java.util.Comparator;
import java.util.List;
import java.util.logging.Logger;

public class BranchService {
    private static final Logger LOG = Logger.getLogger(BranchService.class.getName());
    private final Repository<Branch, String> branches;

    public BranchService(Repository<Branch, String> branches) {
        this.branches = branches;
    }

    public void addBranch(Branch branch) {
        if (branches.existsById(branch.id())) {
            throw new DuplicateEntityException("Branch", branch.id());
        }
        branches.save(branch);
        LOG.info("Branch added: " + branch.id() + " (" + branch.name() + ")");
    }

    public Branch requireBranch(String branchId) {
        return branches.findById(branchId).orElseThrow(() -> new EntityNotFoundException("Branch", branchId));
    }

    public List<Branch> getAllBranches() {
        return branches.findAll().stream().sorted(Comparator.comparing(Branch::id)).toList();
    }
}
