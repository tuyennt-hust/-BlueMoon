import { Box, Flex, Grid, IconButton, useColorMode } from '@chakra-ui/react';
import PropTypes from 'prop-types';
import React from 'react';
import Footer from 'components/footer/FooterAuth';
import { IoMdMoon, IoMdSunny } from 'react-icons/io';

export default function AuthIllustration({ children, illustrationBackground }) {
  const { colorMode, toggleColorMode } = useColorMode();
  const dark = colorMode === 'dark';
  return (
    <Grid minH="100vh" templateColumns={{ base: 'minmax(0, 1fr)', xl: 'minmax(0, 3fr) minmax(0, 2fr)' }}>
      <Flex as="main" direction="column" minW={0} px={{ base: 4, md: 8 }}>
        <IconButton
          alignSelf="flex-end"
          mt={3}
          minW="touchTarget"
          minH="touchTarget"
          variant="ghost"
          aria-label={dark ? 'Bật giao diện sáng' : 'Bật giao diện tối'}
          icon={dark ? <IoMdSunny /> : <IoMdMoon />}
          onClick={toggleColorMode}
        />
        <Box flex={1} w="100%" maxW="670px" mx="auto">
          {children}
        </Box>
        <Footer />
      </Flex>
      <Box
        aria-hidden="true"
        display={{ base: 'none', xl: 'block' }}
        bgImage={`url(${illustrationBackground})`}
        bgSize="cover"
        bgPosition="center"
        borderBottomLeftRadius="120px"
      />
    </Grid>
  );
}

AuthIllustration.propTypes = {
  children: PropTypes.node,
  illustrationBackground: PropTypes.string,
};
