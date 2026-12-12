import { Box, Heading, SimpleGrid, Text } from '@chakra-ui/react';
import { Link } from 'react-router-dom';

export default function DashboardOverview({ actions }) {
  return (
    <Box as="section" aria-label="Truy cập nhanh" pt={{ base: 10, md: 16 }}>
      <Heading as="h2" size="md" mb={4}>Truy cập nhanh</Heading>
      <SimpleGrid columns={{ base: 1, md: 2, xl: 3 }} spacing={4}>
        {actions.map(({ href, title, description }) => (
          <Box as={Link} to={href} key={href} display="block" p={{ base: 4, md: 5 }}
            bg="surface" borderWidth="1px" borderColor="hairline" borderRadius="panel"
            _hover={{ borderColor: 'focusRing' }}>
            <Heading as="h3" size="sm" color="ink" mb={2}>{title}</Heading>
            <Text color="mutedInk" fontSize="sm">{description}</Text>
          </Box>
        ))}
      </SimpleGrid>
    </Box>
  );
}
