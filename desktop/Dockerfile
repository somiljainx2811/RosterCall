FROM fedora:44
RUN dnf install -y python3 python3-devel python3-tkinter gcc-c++ cmake make dejavu-sans-fonts && dnf clean all
WORKDIR /app
COPY requirements.txt .
RUN python3 -m venv /venv && /venv/bin/pip install --no-cache-dir -r requirements.txt
COPY *.py ./
ENV ROSTERCALL_DATA_DIR=/data
CMD ["/venv/bin/python", "main.py"]
