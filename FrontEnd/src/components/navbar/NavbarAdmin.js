import { Box, Breadcrumb, BreadcrumbItem, BreadcrumbLink, Flex, Heading, Text } from '@chakra-ui/react';
import { Link, useLocation } from 'react-router-dom';
import PropTypes from 'prop-types';
import React from 'react';
import AdminNavbarLinks from 'components/navbar/NavbarLinksAdmin';

export default function AdminNavbar({ secondary, message, brandText }) {
  const { pathname } = useLocation();
  const homeRoute = pathname.startsWith('/admin') ? '/admin/data-tables' : '/user/profile';

  return (
    <Box as="header" bg="surface" borderBottomWidth="1px" borderColor="hairline"
      px={{ base: 5, md: '30px' }} py={{ base: 3, md: 4 }}>
      <Flex justify="space-between" align={{ base: 'start', md: 'center' }}
        direction={{ base: 'column', md: 'row' }} gap={3}>
        <Box minW={0}>
          <Breadcrumb color="mutedInk" fontSize="sm" mb={1}>
            <BreadcrumbItem>
              <BreadcrumbLink as={Link} to={homeRoute}>Tổng quan</BreadcrumbLink>
            </BreadcrumbItem>
            <BreadcrumbItem isCurrentPage>
              <Text aria-current="page">{brandText}</Text>
            </BreadcrumbItem>
          </Breadcrumb>
          <Heading as="h1" color="ink" fontSize={{ base: 'xl', md: '2xl' }}>
            {brandText}
          </Heading>
        </Box>
        <Box flexShrink={0} maxW="100%"><AdminNavbarLinks secondary={secondary} /></Box>
      </Flex>
      {secondary && message ? <Text color="mutedInk" mt={2}>{message}</Text> : null}
    </Box>
  );
}

AdminNavbar.propTypes = {
  brandText: PropTypes.string,
  message: PropTypes.string,
  secondary: PropTypes.bool,
};
