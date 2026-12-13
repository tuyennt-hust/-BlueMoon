import { SimpleGrid, Stack } from "@chakra-ui/react";
import General from "views/user/profile/components/General";
import ApartmentList from "./components/ApartmentList";
import HeadChangeRequest from "./components/HeadChangeRequest";
import React from "react";

export default function Overview() {
  return (
    <SimpleGrid columns={{ base: 1, lg: 2 }} spacing={5} alignItems="start">
      <General minW={0} />
      <Stack spacing={5} minW={0}>
        <ApartmentList />
        <HeadChangeRequest />
      </Stack>
    </SimpleGrid>
  );
}
