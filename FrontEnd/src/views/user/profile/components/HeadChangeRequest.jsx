import React, { useEffect, useRef, useState } from 'react';
import { Alert, AlertIcon, Button, Heading, Spinner, Stack, Text } from '@chakra-ui/react';
import Card from 'components/card/Card.js';
import api from 'services/apiConfig';

export default function HeadChangeRequest(props) {
  const [householdIds, setHouseholdIds] = useState([]);
  const [loading, setLoading] = useState(true);
  const [pendingId, setPendingId] = useState(null);
  const [submitted, setSubmitted] = useState(false);
  const [error, setError] = useState('');
  const active = useRef(true);

  useEffect(() => {
    active.current = true;
    let current = true;
    api.get('/user/households/head-change-eligibility').then(({ data }) => {
      if (current && Array.isArray(data)) {
        setHouseholdIds(data.filter((id) => Number.isSafeInteger(id) && id > 0));
      }
    }).catch(() => {
      if (current) setError('Không tải được thông tin hộ cư trú. Vui lòng tải lại trang.');
    }).finally(() => {
      if (current) setLoading(false);
    });
    return () => {
      current = false;
      active.current = false;
    };
  }, []);

  const submit = async (householdId) => {
    setPendingId(householdId);
    setError('');
    try {
      await api.post('/user/households/' + householdId + '/head-change-requests');
      if (!active.current) return;
      setHouseholdIds((ids) => ids.filter((id) => id !== householdId));
      setSubmitted(true);
    } catch (requestError) {
      if (active.current) {
        setError(requestError.response?.data?.message || 'Không gửi được yêu cầu đổi chủ hộ. Vui lòng thử lại.');
      }
    } finally {
      if (active.current) setPendingId(null);
    }
  };

  return (
    <Card {...props}>
      <Stack spacing={3}>
        <Heading as="h2" size="md">Đổi chủ hộ</Heading>
        {loading && <Spinner aria-label="Đang tải thông tin hộ cư trú" />}
        {error && <Alert status="error"><AlertIcon />{error}</Alert>}
        {submitted && <Alert status="success"><AlertIcon />Đã gửi yêu cầu đổi chủ hộ.</Alert>}
        {!loading && !error && !submitted && !householdIds.length
          && <Text>Hiện không có hộ đủ điều kiện gửi yêu cầu đổi chủ hộ.</Text>}
        {householdIds.map((householdId) => (
          <Button
            key={householdId}
            colorScheme="blue"
            alignSelf="flex-start"
            isLoading={pendingId === householdId}
            isDisabled={pendingId != null}
            onClick={() => submit(householdId)}
          >
            Gửi yêu cầu đổi chủ hộ cho hộ #{householdId}
          </Button>
        ))}
      </Stack>
    </Card>
  );
}
