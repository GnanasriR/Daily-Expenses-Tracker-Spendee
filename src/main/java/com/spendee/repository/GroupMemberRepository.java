package com.spendee.repository;

import com.spendee.model.GroupMember;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface GroupMemberRepository extends JpaRepository<GroupMember, Long> {

    List<GroupMember> findByGroupIdOrderByIdAsc(Long groupId);

    Optional<GroupMember> findByIdAndGroupId(Long id, Long groupId);
}
